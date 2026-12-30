package org.cangnova.cangjie.ide.completion.impl.cfir.sections

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.components.CaScopeKind
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassifierSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolUnavailableException
import org.cangnova.cangjie.analysis.api.symbols.markers.CaNamedSymbol
import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.CompletionRequest
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionOrigin
import org.cangnova.cangjie.ide.completion.api.lookup.ImportCost
import org.cangnova.cangjie.ide.completion.impl.cfir.CfirCompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.context.positionContext
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionKind
import org.cangnova.cangjie.name.Name

/**
 * 顶层声明、类型与包候选。
 *
 * 候选来自 Analysis 的**导入作用域上下文**：它已经按编译器顺序组合了本文件顶层声明、
 * 同包成员、显式导入（含别名）与语言默认导入。按 PSI 声明列表自行拼候选会丢掉
 * 导入别名与来源优先级，也无法区分「已导入」与「需要导入」。
 *
 * 导入来源决定排序成本：已在本文件作用域可见的候选排在需要追加 import 的候选之前，
 * 这一区分由 `importCost` 表达，而不是由两个区段各自硬编码权重。
 *
 * 成员访问位置不使用本区段：那里的候选必须来自接收者类型。
 */
@OptIn(CaExperimentalApi::class)
class CfirTopLevelCompletionSection :
    CfirCompletionSection(
        id = ID,
        executionPriority = PRIORITY,
        supportedPositionKinds =
            setOf(
                CompletionPositionKind.EXPRESSION,
                CompletionPositionKind.TYPE,
                CompletionPositionKind.FUNCTION_BODY,
                CompletionPositionKind.CODE_FRAGMENT_EXPRESSION,
                CompletionPositionKind.CODE_FRAGMENT_BLOCK,
                CompletionPositionKind.DECLARATION_NAME,
                CompletionPositionKind.NAMED_ARGUMENT,
                CompletionPositionKind.OPERATOR,
            ),
    ) {
    /**
     * 计算当前位置的顶层与导入候选。
     */
    override fun compute(request: CompletionRequest): List<CompletionSnapshot> {
        val position = request.completionPosition
        val context = request.positionContext.kind
        val file = position.containingCjFile ?: return emptyList()
        val prefix = request.prefix
        val nameFilter: (Name) -> Boolean = { name ->
            prefix.isEmpty() || name.asString().startsWith(prefix)
        }
        return analyze(file) {
            val importing = file.importingScopeContext
            buildList {
                // 同一类可同时来自文件和包 scope，只在最高优先级来源枚举一次构造器集合。
                val seenClassifiers = hashSetOf<String>()
                val higherPriorityNames = hashSetOf<String>()
                for (entry in importing.scopes) {
                    // 词法层由局部区段负责；这里只取文件、包与导入来源。
                    if (entry.kind == CaScopeKind.LOCAL_SCOPE) continue
                    // 文件与包作用域的声明在当前文件已直接可达；导入层同样无需再写 import。
                    val origin = originFor(entry.kind)
                    val classifiers = entry.scope.classifiers(nameFilter).toList()
                    for (classifier in classifiers) {
                        // 高优先级文件/包分类器遮蔽低优先级默认导入的同名类型。
                        // 同一 scope 中的歧义候选仍完整保留，不能按一个名字任取一项。
                        if ((classifier as? CaNamedSymbol)?.name?.asString() in higherPriorityNames) continue
                        if (!seenClassifiers.add(classifierIdentityKey(classifier))) continue
                        for (snapshot in classifierCandidates(classifier, request, origin, context)) {
                            if (prefix.isEmpty() || snapshot.lookupString.startsWith(prefix)) add(snapshot)
                        }
                    }
                    classifiers.mapNotNullTo(higherPriorityNames) { (it as? CaNamedSymbol)?.name?.asString() }
                    for (callable in entry.scope.callables(nameFilter)) {
                        if (!callable.isCompletableIdentifier()) continue
                        if (!callable.matchesPrefix(prefix)) continue
                        // 与分类器候选同等对待：单个 callable 的符号不可恢复时只丢该候选，
                        // 不能让一条坏声明把整个区段（以及后续区段）带走。
                        val snapshot = completionSnapshotOrNull {
                            callableSnapshot(
                                callable,
                                CompletionItemKind.TOP_LEVEL,
                                origin,
                                ImportCost.DIRECT,
                                documentStamp = request.documentStamp,
                            )
                        } ?: continue
                        add(snapshot)
                    }
                }
            }.distinctByIdentity()
        }
    }

    /**
     * 枚举一个类的全部构造器。
     *
     * 构造器由 declared-member scope 的专用通道返回，包含源码声明、生成的默认构造器和 CJO 符号。
     * 不能经 callables 通道，也不能逐个恢复反编译 PSI 后再将构造器解析回同一批符号。
     */
    private fun CaSession.constructorsOf(classLike: CaClassLikeSymbol): List<CaConstructorSymbol> {
        val classSymbol = classLike as? CaClassSymbol ?: return emptyList()
        return classSymbol.declaredMemberScope.constructors.toList()
    }

    /**
     * 一个分类器在当前位置上应当产出哪些候选。
     *
     * 位置决定形态：**调用位置**（表达式、函数体、代码片段）上，用户写的是「用这个类型造一个值」，
     * 因此给**构造器候选**——带括号、尾文本显示实参组合；**类型位置**上写的是类型本身，
     * 给类型候选（跟随左括号会让用户写出 `List(` 这种非法源码）。
     *
     * 一个类有多个构造器时逐个给：它们共享同一个 ClassId，靠尾文本区分。
     * 只给一个会让用户无从选择调用哪一种，而「参数组合」正是这里要传达的信息。
     *
     * **单候选失败不影响区段**：库声明的符号可能在本会话不可恢复，此时丢弃该构造器候选；
     * 若全部构造器都不可用，则退回不带括号的类型候选，保证该类仍然可见。
     * 区段级失败仍必须上抛（见 [CfirCompletionSection.compute] 契约），
     * 这里的隔离只针对“候选数据缺失”这一类可预期失败。
     */
    private fun CaSession.classifierCandidates(
        classifier: CaClassifierSymbol,
        request: CompletionRequest,
        origin: CompletionOrigin,
        positionKind: CompletionPositionKind,
    ): List<CompletionSnapshot> {
        val classLike = classifier as? CaClassLikeSymbol
        if (classLike != null && positionKind in CONSTRUCTIBLE_POSITIONS) {
            val constructors = try {
                constructorsOf(classLike)
            } catch (unavailable: CaSymbolUnavailableException) {
                unavailable.logCompletionDegradation("classifier constructors")
                emptyList()
            }
            if (constructors.isNotEmpty()) {
                val constructorSnapshots = constructors.mapIndexedNotNull { ordinal, constructor ->
                    completionSnapshotOrNull {
                        classifierSnapshot(
                            classifier,
                            CompletionItemKind.TOP_LEVEL,
                            origin,
                            ImportCost.DIRECT,
                            documentStamp = request.documentStamp,
                            constructor = ConstructorCompletionCandidate(constructor, ordinal),
                        )
                    }
                }
                if (constructorSnapshots.isNotEmpty()) return constructorSnapshots
            }
        }
        return listOfNotNull(
            completionSnapshotOrNull {
                classifierSnapshot(
                    classifier,
                    CompletionItemKind.TOP_LEVEL,
                    origin,
                    ImportCost.DIRECT,
                    documentStamp = request.documentStamp,
                )
            },
        )
    }

    /**
     * 渲染单个候选；符号不可用时丢弃该候选，其余候选照常产出。
     */
    private inline fun completionSnapshotOrNull(render: () -> CompletionSnapshot): CompletionSnapshot? = try {
        render()
    } catch (unavailable: CaSymbolUnavailableException) {
        unavailable.logCompletionDegradation("classifier candidate")
        null
    }

    /**
     * 把作用域来源映射为候选来源。
     *
     * 包成员与导入来源分开：前者是「同包直接可达」，后者是「靠 import 可达」，
     * 二者在需要追加 import 与冲突时的处理并不相同。
     */
    private fun originFor(kind: CaScopeKind): CompletionOrigin = when {
        kind.isImporting -> CompletionOrigin.IMPORT
        kind == CaScopeKind.PACKAGE_MEMBER_SCOPE -> CompletionOrigin.TOP_LEVEL
        else -> CompletionOrigin.TOP_LEVEL
    }

    companion object {
        /**
         * 区段标识。
         */
        const val ID: String = "cfir.topLevel"

        /**
         * 执行优先级：顶层候选需要作用域拼接，慢于词法与成员候选。
         */
        const val PRIORITY: Int = 30

        /**
         * 会产出**构造器候选**的位置。
         *
         * 判据是「用户在这里写的是一个值」：表达式、函数体与代码片段。
         * 类型位置不在其中——那里候选要能被当作类型名使用，跟随左括号会写出非法源码。
         */
        private val CONSTRUCTIBLE_POSITIONS = setOf(
            CompletionPositionKind.EXPRESSION,
            CompletionPositionKind.FUNCTION_BODY,
            CompletionPositionKind.CODE_FRAGMENT_EXPRESSION,
            CompletionPositionKind.CODE_FRAGMENT_BLOCK,
        )
    }
}

/**
 * 判断 callable 名称是否匹配补全前缀。
 */
@OptIn(CaExperimentalApi::class)
internal fun CaCallableSymbol.matchesPrefix(prefix: String): Boolean =
    prefix.isEmpty() || (this as? CaNamedSymbol)?.name?.asString()?.startsWith(prefix) == true

/**
 * 判断分类器名称是否匹配补全前缀。
 */
@OptIn(CaExperimentalApi::class)
internal fun CaClassifierSymbol.matchesClassifierPrefix(prefix: String): Boolean =
    prefix.isEmpty() || (this as? CaNamedSymbol)?.name?.asString()?.startsWith(prefix) == true
