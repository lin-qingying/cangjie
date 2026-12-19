

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.openapi.util.registry.Registry
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.*
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.isAutonomousElement
import org.cangnova.cangjie.analysis.low.level.api.cfir.lazy.resolve.elementCanBeLazilyResolved
import org.cangnova.cangjie.analysis.low.level.api.cfir.macro.LLCfirMacroSemanticSnapshot
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.llCfirResolvableSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.body
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.isPartialAnalyzable
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.isPartialBodyResolvable
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.correspondingField
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.realPsi
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.psi.CjAnnotation
import org.cangnova.cangjie.psi.CjArrayAccessExpression
import org.cangnova.cangjie.psi.CjBinaryExpression
import org.cangnova.cangjie.psi.CjBlockExpression
import org.cangnova.cangjie.psi.CjCallElement
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjConstructorCalleeExpression
import org.cangnova.cangjie.psi.CjContainerNode
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjExpressionWithLabel
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjImportDirective
import org.cangnova.cangjie.psi.CjOperationReferenceExpression
import org.cangnova.cangjie.psi.CjOptionType
import org.cangnova.cangjie.psi.CjPackageDirective
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjParenthesizedExpression
import org.cangnova.cangjie.psi.CjPrefixExpression
import org.cangnova.cangjie.psi.CjQualifiedExpression
import org.cangnova.cangjie.psi.CjRangeExpression
import org.cangnova.cangjie.psi.CjSafeQualifiedExpression
import org.cangnova.cangjie.psi.CjSuperExpression
import org.cangnova.cangjie.psi.CjSuperTypeCallEntry
import org.cangnova.cangjie.psi.CjThisExpression
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.CjValueArgument
import org.cangnova.cangjie.psi.CjValueArgumentName
import org.cangnova.cangjie.source.CjFakeSourceElementKind

/**
 * Collects [KT -> CFIR][CjToCfirMapping] mapping and [diagnostics][FileStructureElementDiagnostics] for [declaration].
 *
 * @param declaration is a fully resolved declaration (not necessary in [CfirResolvePhase.BODY_RESOLVE] phase)
 *
 * @see FileStructure
 * @see org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.cfir.LLCfirStructureElementDiagnosticsCollector
 */
internal sealed class FileStructureElement(
    /**
     * 当前结构元素所代表的 CFIR 声明。
     */
    val declaration: CfirDeclaration,
    /**
     * 当前结构元素的 diagnostics 懒加载包装。
     */
    val diagnostics: FileStructureElementDiagnostics,
    elementMapper: LLElementMapper = LLEagerElementMapper(declaration),
) {
    /**
     * 当前结构元素的 PSI 到 CFIR 映射入口。
     */
    val mappings: CjToCfirMapping = CjToCfirMapping(elementMapper)

    companion object {
        fun recorderFor(
            fir: CfirDeclaration,
            macroSemanticSnapshot: LLCfirMacroSemanticSnapshot? = null,
        ): CfirElementsRecorder =
            when {
                fir is CfirFile -> {
                    RootStructureElement.Recorder(fir)
                }

                fir is CfirClassDeclaration -> {
                    ClassDeclarationStructureElement.Recorder(fir, macroSemanticSnapshot)
                }

                fir is CfirExtend -> {
                    ExtendDeclarationStructureElement.Recorder(fir, macroSemanticSnapshot)
                }

                else -> {
                    DeclarationStructureElement.Recorder
                }
            }
    }
}

/**
 * 对外暴露的 PSI 到 CFIR 元素映射包装。
 */
internal class CjToCfirMapping(
    private val elementMapper: LLElementMapper,
) {
    /**
     * 返回指定 PSI 元素对应的 CFIR 元素。
     */
    fun get(element: CjElement): CfirElement? = elementMapper(element)

    companion object {
        fun getCfir(
            element: CjElement,
            @Suppress("UNUSED_PARAMETER") session: CfirSession,
            mapping: Map<CjElement, CfirElement>,
        ): CfirElement? {
            var current: PsiElement? = element
            while (
                current == element ||
                current is CjUserType ||
                current is CjTypeReference ||
                current is CjDotQualifiedExpression ||
                current is CjOptionType
            ) {
                // We are still referring to the same element with possible type parameter/name qualification/nullability,
                // hence it is always correct to return a corresponding element if present
                if (current is CjElement) mapping[current]?.let { return it }
                current = current.parent
            }

            // Here current is the lowest ancestor that has different corresponding text
            return when (current) {
                // Constants with unary operation (i.e., +1 or -1) are saved as a leaf element of CFIR tree
                is CjPrefixExpression,
                // There is no separate element for annotation construction call
                is CjAnnotation,
                // We replace a source for selector with the whole expression
                is CjSafeQualifiedExpression,
                // There is no separate CFIR node for this in this@foo expressions, same for super@Foo
                is CjThisExpression,
                is CjSuperExpression,
                // Part of the path in import/package directives has no CFIR node
                is CjImportDirective,
                is CjPackageDirective,
                // Super type refs are not recorded
                is CjSuperTypeCallEntry,
                -> {
                    mapping[current as CjElement]
                }

                is CjCallExpression -> {
                    // Case 1:
                    // If we have, say, A(), reference A is not recorded, while call A() is recorded.
                    //
                    // Case 2:
                    // A<Ty> and B<Ty> in `A<Ty>.B<Ty>` are both calls, but neither A nor B nor B<Ty> are recorded.
                    // Only A<Ty> and the whole qualified expression (as CfirResolvedQualifier) are recorded.
                    val parent = current.parent
                    if (current.valueArgumentList == null &&
                        parent is CjQualifiedExpression &&
                        parent.selectorExpression == current
                    ) {
                        mapping[parent]
                    } else {
                        mapping[current]
                    }
                }

                is CjParenthesizedExpression -> {
                    null
                }

                // Here there is no separate CFIR node for partial operator calls (like for a[i] = 1, there is no separate node for a[i])
                is CjBinaryExpression -> {
                    if (element is CjArrayAccessExpression || element is CjOperationReferenceExpression) {
                        mapping[current]
                    } else {
                        null
                    }
                }

                // 范围表达式有自己的 CFIR 节点，运算符引用应定位到该节点；它不再继承 CjBinaryExpression。
                is CjRangeExpression -> {
                    if (element is CjOperationReferenceExpression) {
                        mapping[current]
                    } else {
                        null
                    }
                }

                is CjBlockExpression -> {
                    null
                }

                is PsiErrorElement -> {
                    null
                }

                // Value argument names and corresponding references are not part of the CFIR tree
                is CjValueArgumentName -> {
                    mapping[current.parent as CjValueArgument]
                }

                is CjContainerNode -> {
                    val parent = current.parent
                    // Labels in labeled expression (i.e., return@foo) have no CFIR node
                    if (parent is CjExpressionWithLabel) mapping[parent] else null
                }

                // Enum entries/annotation entries constructor calls
                is CjConstructorCalleeExpression -> {
                    mapping[current.parent as CjCallElement]
                }

                // CjParameter for destructuring declaration
                is CjParameter -> {
                    mapping[current as CjElement]
                }

                else -> {
                    null
                }
            }
        }
    }
}

/**
 * class-like 声明对应的文件结构元素。
 */
internal class ClassDeclarationStructureElement(
    file: CfirFile,
    clazz: CfirClassDeclaration,
    moduleComponents: LLCfirModuleResolveComponents,
    additionalMappings: Map<CjElement, CfirElement> = emptyMap(),
    diagnosticsFactory: (FileStructureElementDiagnosticRetriever) -> FileStructureElementDiagnostics =
        ::FileStructureElementDiagnostics,
) : FileStructureElement(
        declaration = clazz,
        diagnostics =
            diagnosticsFactory(
                ClassDiagnosticRetriever(
                    declaration = clazz,
                    file = file,
                    moduleComponents = moduleComponents,
                ),
            ),
        elementMapper =
            LLEagerElementMapper(
                clazz,
                additionalMappings,
                moduleComponents.macroSemanticSnapshotStore.snapshot,
            ),
    ) {
    /**
     * 只记录属于 class-like structure element 的 CFIR 子树。
     */
    class Recorder(
        firClass: CfirClassDeclaration,
        macroSemanticSnapshot: LLCfirMacroSemanticSnapshot? = null,
    ) : CfirElementContainerRecorder(
            container = firClass,
            declarationsToIgnore = firClass.declarationsToIgnore(macroSemanticSnapshot),
            declarationsToSkipMapping = firClass.declarationsWithoutUniquePhysicalStructure(macroSemanticSnapshot),
        )
}

/**
 * extend 声明对应的文件结构元素。
 */
internal class ExtendDeclarationStructureElement(
    file: CfirFile,
    extend: CfirExtend,
    moduleComponents: LLCfirModuleResolveComponents,
    additionalMappings: Map<CjElement, CfirElement> = emptyMap(),
    diagnosticsFactory: (FileStructureElementDiagnosticRetriever) -> FileStructureElementDiagnostics =
        ::FileStructureElementDiagnostics,
) : FileStructureElement(
        declaration = extend,
        diagnostics =
            diagnosticsFactory(
                ExtendDiagnosticRetriever(
                    declaration = extend,
                    file = file,
                    moduleComponents = moduleComponents,
                ),
            ),
        elementMapper =
            LLEagerElementMapper(
                extend,
                additionalMappings,
                moduleComponents.macroSemanticSnapshotStore.snapshot,
            ),
    ) {
    /**
     * 只记录属于 extend structure element 的 CFIR 子树。
     */
    class Recorder(
        firExtend: CfirExtend,
        macroSemanticSnapshot: LLCfirMacroSemanticSnapshot? = null,
    ) : CfirElementContainerRecorder(
            container = firExtend,
            declarationsToIgnore = firExtend.declarationsToIgnore(macroSemanticSnapshot),
            declarationsToSkipMapping = firExtend.declarationsWithoutUniquePhysicalStructure(macroSemanticSnapshot),
        )
}

/** @see ClassDeclarationStructureElement */
internal fun CfirClassDeclaration.declarationsToIgnore(macroSemanticSnapshot: LLCfirMacroSemanticSnapshot? = null): Set<CfirDeclaration> {
    val semanticFile = macroSemanticSnapshot?.containerFile(this)
    return declarations
        .filter { declaration ->
            !declaration.isPartOfClassStructureElement &&
                declaration.hasIndependentStructure(macroSemanticSnapshot, semanticFile)
        }.toSet()
}

/**
 * extend 的成员声明各自拥有独立的 `DeclarationStructureElement`，与 class-like 成员一致，
 * 不归入 extend 自身的 structure element。
 */
internal fun CfirExtend.declarationsToIgnore(macroSemanticSnapshot: LLCfirMacroSemanticSnapshot? = null): Set<CfirDeclaration> {
    val semanticFile = macroSemanticSnapshot?.containerFile(this)
    return declarations
        .filter { declaration ->
            declaration.hasIndependentStructure(macroSemanticSnapshot, semanticFile)
        }.toSet()
}

/** 根、类和 extend 按同一份源码声明归属划分结构；非物理原树也拥有独立成员结构。 */
internal fun CfirDeclaration.sourceDeclarationIn(
    sourceFile: CjFile,
    snapshot: LLCfirMacroSemanticSnapshot?,
): CjDeclaration? {
    if (snapshot?.isDeclarationReplacementOutput(this, sourceFile) == true) {
        return snapshot.physicalSourceForDeclaration(this, sourceFile)
    }
    return (realPsi as? CjDeclaration)?.takeIf { it.containingFile === sourceFile }
}

/** 独立结构由实际非局部源码声明决定；宏输出仍要求唯一 carrier。 */
private fun CfirDeclaration.hasIndependentStructure(
    macroSemanticSnapshot: LLCfirMacroSemanticSnapshot?,
    semanticFile: CfirFile?,
): Boolean {
    if (macroSemanticSnapshot != null && semanticFile != null &&
        macroSemanticSnapshot.isDeclarationReplacementOutput(this, semanticFile)
    ) {
        return macroSemanticSnapshot.hasUniquePhysicalSourceForDeclaration(this, semanticFile)
    }
    val psi = realPsi as? CjDeclaration ?: return false
    return sourceDeclarationIn(psi.containingCjFile, macroSemanticSnapshot) === psi &&
        psi.isAutonomousElement && elementCanBeLazilyResolved(psi)
}

/** 一对多宏输出没有可供 PSI 唯一反查的独立 source mapping。 */
private fun CfirDeclaration.hasAmbiguousPhysicalReplacement(
    macroSemanticSnapshot: LLCfirMacroSemanticSnapshot?,
    semanticFile: CfirFile?,
): Boolean =
    macroSemanticSnapshot != null && semanticFile != null &&
        macroSemanticSnapshot.isDeclarationReplacementOutput(this, semanticFile) &&
        !macroSemanticSnapshot.hasUniquePhysicalSourceForDeclaration(this, semanticFile)

private fun CfirClassDeclaration.declarationsWithoutUniquePhysicalStructure(
    macroSemanticSnapshot: LLCfirMacroSemanticSnapshot?,
): Set<CfirDeclaration> {
    val semanticFile = macroSemanticSnapshot?.containerFile(this)
    return declarations.filter { it.hasAmbiguousPhysicalReplacement(macroSemanticSnapshot, semanticFile) }.toSet()
}

private fun CfirExtend.declarationsWithoutUniquePhysicalStructure(
    macroSemanticSnapshot: LLCfirMacroSemanticSnapshot?,
): Set<CfirDeclaration> {
    val semanticFile = macroSemanticSnapshot?.containerFile(this)
    return declarations.filter { it.hasAmbiguousPhysicalReplacement(macroSemanticSnapshot, semanticFile) }.toSet()
}

/**
 * The recorder is supposed to visit only elements that belong to the [container].
 *
 * For instance, it should visit annotations, but not regular declarations.
 */
internal abstract class CfirElementContainerRecorder(
    /**
     * 当前 recorder 所属的容器声明。
     */
    private val container: CfirDeclaration,
    /**
     * 当前容器映射时需要跳过的嵌套声明集合。
     */
    private val declarationsToIgnore: Set<CfirDeclaration>,
    /** 有歧义的 replacement 输出仍由父结构收集诊断，但不能生成任意的 PSI 到 CFIR 映射。 */
    private val declarationsToSkipMapping: Set<CfirDeclaration> = emptySet(),
) : CfirElementsRecorder() {
    /**
     * 只记录属于容器的元素；嵌套声明交给声明结构 recorder 处理。
     */
    override fun visitElement(
        element: CfirElement,
        data: MutableMap<CjElement, CfirElement>,
    ) {
        // Entry point to the visitor
        if (element === container) {
            return super.visitElement(element, data)
        }

        val recordElement =
            if (element is CfirDeclaration) {
                element !in declarationsToIgnore && element !in declarationsToSkipMapping
            } else {
                true
            }

        if (recordElement) {
            // A separate recorder is called here as we don't have to check
            // conditions for nested elements – they should be recorded deeply
            element.accept(DeclarationStructureElement.Recorder, data)
        }
    }
}

/**
 * Whether a class member declaration is a part of the [ClassDeclarationStructureElement].
 *
 * [CfirClassLikeDeclaration] 作为 class-like 结构单元的锚点；
 * regular class 产生的 synthetic 声明（如 implicit constructor）也归并在此结构单元中。
 * This is necessary to process diagnostics from such elements as they don't have real sources
 * (and a dedicated [FileStructureElement] as a consequence).
 *
 * @see ClassDeclarationStructureElement
 * @see ClassDiagnosticRetriever
 */
internal val CfirDeclaration.isPartOfClassStructureElement: Boolean
    get() =
        when (source?.kind) {
            CjFakeSourceElementKind.ImplicitConstructor,
            CjFakeSourceElementKind.ClassDelegationField,
            -> true

            else -> false
        }

/**
 * 普通非局部声明对应的文件结构元素。
 */
internal class DeclarationStructureElement(
    file: CfirFile,
    declaration: CfirDeclaration,
    moduleComponents: LLCfirModuleResolveComponents,
    additionalMappings: Map<CjElement, CfirElement> = emptyMap(),
    diagnosticsFactory: (FileStructureElementDiagnosticRetriever) -> FileStructureElementDiagnostics =
        ::FileStructureElementDiagnostics,
) : FileStructureElement(
        declaration = declaration,
        diagnostics =
            diagnosticsFactory(
                SingleNonLocalDeclarationDiagnosticRetriever(
                    declaration = declaration,
                    file = file,
                    moduleComponents = moduleComponents,
                ),
            ),
        elementMapper = createMapper(declaration, additionalMappings),
    ) {
    private companion object {
        private val IS_PARTIAL_RESOLVE_ENABLED by lazy(LazyThreadSafetyMode.PUBLICATION) {
            Registry.`is`("kotlin.analysis.partialBodyAnalysis", true)
        }

        /**
         * 为声明创建 eager 或 partial body PSI->CFIR mapper。
         */
        private fun createMapper(
            declaration: CfirDeclaration,
            additionalMappings: Map<CjElement, CfirElement>,
        ): LLElementMapper {
            val partialBodyMapper = createPartialBodyMapperIfApplicable(declaration, additionalMappings)
            if (partialBodyMapper != null) {
                return partialBodyMapper
            }

            declaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
            return LLEagerElementMapper(declaration, additionalMappings)
        }

        /**
         * 如果声明支持 partial body analysis，则创建 partial body mapper。
         */
        private fun createPartialBodyMapperIfApplicable(
            declaration: CfirDeclaration,
            additionalMappings: Map<CjElement, CfirElement>,
        ): LLElementMapper? {
            if (!IS_PARTIAL_RESOLVE_ENABLED) {
                return null
            }

            val bodyBlock = declaration.body
            if (!declaration.isPartialBodyResolvable || bodyBlock == null || declaration.resolvePhase >= CfirResolvePhase.BODY_RESOLVE) {
                return null
            }

            require(declaration.resolvePhase >= CfirResolvePhase.BODY_RESOLVE.previous)

            // 仓颉主干当前没有 Kotlin FIR 的 empty/single-expression block 声明形态，
            // partial body 分支只保留主干真实存在的 lazy block 与普通 block。
            val isPartiallyResolvable =
                when (bodyBlock) {
                    // Optimistic (however, below we also check the PSI statement count)
                    is CfirLazyBlock -> true

                    else -> bodyBlock.isPartialAnalyzable
                }

            if (!isPartiallyResolvable) {
                return null
            }

            val session = declaration.llCfirResolvableSession ?: return null
            val psiDeclaration = declaration.realPsi as? CjDeclaration
            val psiBodyBlock = psiDeclaration?.bodyBlock
            val psiStatements = psiBodyBlock?.statements?.takeIf { it.size > 1 } ?: return null

            // Although we don't require the body to be resolved here, its changes must invalidate the element mapper.
            // Note that there might be changes in a number of statements, so here we keep the guarantee – a partial element mapper
            // is only created if there are more than one body statement.
            LLCfirDeclarationModificationService.bodyResolved(declaration, phase = CfirResolvePhase.BODY_RESOLVE)

            return LLPartialBodyElementMapper(
                declaration,
                psiDeclaration,
                psiBodyBlock,
                psiStatements,
                session,
                additionalMappings,
            )
        }
    }

    /**
     * 普通声明的 eager recorder。
     */
    object Recorder : AbstractRecorder()

    /**
     * A recorder that skips content analyzed on the [CfirResolvePhase.BODY_RESOLVE] phase.
     *
     * Sic! The recorder currently is only intended to be used for computing signature mappings in [LLPartialBodyElementMapper]
     * for [isPartialBodyResolvable] declarations.
     * For other usages, the behavior is unspecified.
     */
    class SignatureRecorder(
        private val declaration: CfirDeclaration,
    ) : AbstractRecorder() {
        /**
         * 当前遍历节点的父 CFIR 元素，用于过滤 body/default value/delegation call。
         */
        private var parent: CfirElement? = null

        // Sic! The declaration might be resolved to 'BODY_RESOLVE' in some other thread while we traverse over it.

        /**
         * 记录 signature 相关元素，跳过 body、默认值和构造委托调用。
         */
        override fun visitElement(
            element: CfirElement,
            data: MutableMap<CjElement, CfirElement>,
        ) {
            // Skip elements only directly nested in the declaration.
            // Note that annotation values technically can contain arbitrary code that we don't want to filter out here.
            val currentParent = parent

            if (element is CfirBlock && currentParent == declaration) {
                // Skip declaration body
                return
            }

            if (element is CfirExpression && currentParent is CfirValueParameter && currentParent.defaultValue == element) {
                // Skip default value parameters
                return
            }

            if (element is CfirFunctionCall && element.origin.isConstructorDelegation && currentParent is CfirConstructor &&
                currentParent == declaration
            ) {
                // Skip delegated constructors
                return
            }

            cacheElement(element, data)

            try {
                parent = element
                element.acceptChildren(this, data)
            } finally {
                parent = currentParent
            }
        }
    }

    /**
     * body block 子树 recorder，跳过已经由顶层 statement 直接记录的元素。
     */
    class BodyBlockRecorder(
        block: CfirBlock,
    ) : AbstractRecorder() {
        /**
         * body block 的顶层语句集合。
         */
        private val statements = block.statements.toSet()

        /**
         * 跳过顶层 statement 自身，继续记录 statement 内部元素。
         */
        override fun visitElement(
            element: CfirElement,
            data: MutableMap<CjElement, CfirElement>,
        ) {
            // Statements are already registered
            if (element !in statements) {
                super.visitElement(element, data)
            }
        }
    }

    /**
     * 声明 structure element recorder 的公共基类。
     */
    abstract class AbstractRecorder : CfirElementsRecorder() {
        /**
         * 主构造器访问时额外记录构造参数对应属性。
         */
        override fun visitConstructor(
            constructor: CfirConstructor,
            data: MutableMap<CjElement, CfirElement>,
        ) {
            super.visitConstructor(constructor, data)

            if (constructor.isPrimary) {
                constructor.valueParameters.forEach { parameter ->
                    parameter.correspondingField?.let { field ->
                        visitFieldVariable(field, data)
                    }
                }
            }
        }
    }
}

/**
 * 整个文件根结构元素。
 *
 * 根结构元素只拥有**文件级**诊断；凡是有独立结构单元的顶层声明都必须被跳过，
 * 否则同一声明内部的诊断会被收集两次。见 [RootStructureElement] 的构造参数说明。
 */
internal class RootStructureElement(
    /** 与当前编译 PSI 同代的文件，供根结构元素记录文件头的 PSI 映射。 */
    sourceCfirFile: CfirFile,
    /** 与符号 provider 处于同一快照的语义 CFIR，专供文件级 diagnostics。 */
    semanticCfirFile: CfirFile,
    /** 已有自己结构单元的最终顶层语义声明；判据是「有自己的真实 PSI」，与 PSI 是否物理无关。 */
    declarationsWithOwnStructure: Set<CfirDeclaration>,
    moduleComponents: LLCfirModuleResolveComponents,
) : FileStructureElement(
        declaration = sourceCfirFile,
        diagnostics =
            FileStructureElementDiagnostics(
                FileDiagnosticRetriever(
                    file = semanticCfirFile,
                    declarationsToIgnore = declarationsWithOwnStructure,
                    moduleComponents = moduleComponents,
                ),
            ),
    ) {
    /**
     * 只记录文件级 PSI 映射；声明中的替换和生成节点由相应声明结构处理。
     */
    class Recorder(
        sourceCfirFile: CfirFile,
    ) : CfirElementContainerRecorder(
            container = sourceCfirFile,
            declarationsToIgnore = sourceCfirFile.declarationsToIgnore,
        )
}

/** @see RootStructureElement */
internal val CfirFile.declarationsToIgnore: Set<CfirDeclaration>
    get() = declarations.toSet()
