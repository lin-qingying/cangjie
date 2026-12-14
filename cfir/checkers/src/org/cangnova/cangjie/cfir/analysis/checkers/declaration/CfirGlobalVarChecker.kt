package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.exportFacts
import org.cangnova.cangjie.cfir.declarations.ownedDefaultParameterHelper
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirIncrementDecrementExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.patterns.CfirBindingPattern
import org.cangnova.cangjie.cfir.patterns.CfirTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.getContainingClass
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjSourceElement
import java.util.ArrayDeque
import java.util.Collections
import java.util.IdentityHashMap

/**
 * 官方 GlobalVarChecker 的包级 def-use 图。
 *
 * 独立于局部/实例的确定赋值流：先检查所有同文件初始化根，再检查跨文件首环。每个根的
 * callable 可达性使用独立队列，保存目标符号及实际引用来源，不从函数名、类型或运行结果猜边。
 * 图只属于当前诊断收集调用，不挂到 session 或 checker singleton。
 */
internal class CfirGlobalVarChecker(
    private val context: CheckerContext,
    private val reporter: DiagnosticReporter,
) {
    private class Definition(
        val declaration: CfirDeclaration,
        val file: CfirFile,
        val name: Name,
        val variables: List<CfirVariable>,
    ) {
        val uses = ArrayList<Use>()
        var order: Int = -1
        var color: Color = Color.WHITE
    }

    private class Use(
        val target: Definition,
        val source: CjSourceElement?,
        val name: Name,
    )

    private enum class Color { WHITE, GRAY, BLACK }

    private val definitions = ArrayList<Definition>()
    private val bySymbol = IdentityHashMap<CfirBasedSymbol<*>, Definition>()
    private var sourceFiles: List<CfirFile> = emptyList()

    fun check(file: CfirFile) {
        val files =
            context.session.cfirProvider
                .getCfirFilesByPackage(file.packageDirective.packageFqName)
                .sortedWith(compareBy({ it.sourceFile?.name ?: it.name }, { it.sourceFile?.path ?: it.name }))
        sourceFiles = files
        // 先只收集包内全局变量和 static init 根；不含初始化根的包不得触发全包 BODY_RESOLVE，
        // 否则会破坏 LL 单文件懒解析，提前解析跨文件未调用声明的函数体。
        for (source in files) source.declarations.forEach { collectDefinitions(source, it) }
        if (definitions.isEmpty()) return
        for (definition in definitions) {
            definition.declaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
            definition.order = nextOrder++
            when (val declaration = definition.declaration) {
                is CfirVariable -> {
                    declaration.initializer?.let { initializer ->
                        // 原普通 VAR_DECL 的纯 lambda 不执行；模式拥有根仍走其原初始化器。
                        if (!declaration.isOrdinaryBinding() || initializer !is CfirAnonymousFunctionExpression) {
                            collectUses(definition, initializer)
                        }
                    }
                }

                is CfirConstructor -> {
                    collectStaticConstructor(definition, declaration)
                }

                else -> {
                    error("A collected initialization root must retain its variable or static constructor")
                }
            }
        }
        var sameFileError = false
        val orderedDefinitions = definitions.sortedWith(compareBy({ files.indexOf(it.file) }, { it.declaration.source?.startOffset ?: 0 }))
        for (definition in orderedDefinitions) {
            val invalid =
                definition.uses.firstOrNull {
                    it.source != null && it.target.file === definition.file && it.target.order >= definition.order
                }
                    ?: continue
            sameFileError = true
            if (sourceFile(invalid.source!!) !== file) continue
            with(context) {
                reporter.reportOn(
                    invalid.source,
                    CfirErrors.GLOBAL_VAR_USED_BEFORE_INITIALIZATION,
                    invalid.name,
                    if (!definition.declaration.isOrdinaryBinding() &&
                        definition.declaration is CfirPatternVariable
                    ) {
                        invalid.name
                    } else {
                        definition.name
                    },
                )
            }
        }
        if (sameFileError) return
        addDefinitionOrderEdges(files)
        val cycle = firstCycle(orderedDefinitions) ?: return
        val source = cycle.source ?: return // 假边没有 Sema 引用；文件依赖环属于后续 GlobalDeclAnalysis。
        if (sourceFile(source) !== file) return
        with(context) { reporter.reportOn(source, CfirErrors.USED_BEFORE_INITIALIZATION, cycle.name) }
    }

    private var nextOrder = 0

    private fun collectDefinitions(
        file: CfirFile,
        declaration: CfirDeclaration,
    ) {
        when (declaration) {
            is CfirPatternVariable -> {
                if (!declaration.isLocal && declaration.symbol.callableId.classId == null) {
                    addDefinition(file, declaration, declaration.pattern.bindingVariables())
                }
            }

            is CfirFieldVariable -> {
                if (!declaration.isLocal &&
                    (declaration.status.isStatic || declaration.symbol.callableId.classId == null)
                ) {
                    addDefinition(file, declaration, listOf(declaration))
                }
            }

            is CfirClass, is CfirStruct -> {
                val owner = declaration as CfirClassDeclaration
                owner.declarations.filterIsInstance<CfirFieldVariable>().filter { it.status.isStatic }.forEach {
                    addDefinition(file, it, listOf(it))
                }
                owner.declarations.filterIsInstance<CfirConstructor>().filter { it.status.isStatic }.forEach {
                    definitions += Definition(it, file, Name.identifier("${owner.name.asString()}.init"), emptyList())
                }
            }

            // 官方包图仅收集全局变量以及 class/struct 的 static 初始化根。
            else -> {
                Unit
            }
        }
    }

    private fun addDefinition(
        file: CfirFile,
        declaration: CfirVariable,
        variables: List<CfirVariable>,
    ) {
        val name =
            when (declaration) {
                is CfirFieldVariable -> {
                    declaration.name
                }

                is CfirPatternVariable -> {
                    declaration.pattern
                        .bindingVariables()
                        .singleOrNull()
                        ?.name ?: Name.ERROR_NAME
                }

                else -> {
                    error("A global initialization definition must retain its field or pattern owner")
                }
            }
        val definition = Definition(declaration, file, name, variables)
        definitions += definition
        variables.forEach { variable -> check(bySymbol.put(variable.symbol.initializationSymbol(), definition) == null) }
    }

    /** static init 的首次字段赋值更新字段根顺序，其余语句仍归实际 static init 根。 */
    private fun collectStaticConstructor(
        definition: Definition,
        constructor: CfirConstructor,
    ) {
        val body = constructor.body ?: return
        val owner = constructor.symbol.getContainingClass()?.cfir as? CfirClassDeclaration
        val fields =
            owner
                ?.declarations
                ?.filterIsInstance<CfirFieldVariable>()
                ?.filter { it.status.isStatic && it.initializer == null }
                .orEmpty()
        val pending = fields.mapNotNull { bySymbol[it.symbol.initializationSymbol()] }.toSet()
        val assigned = Collections.newSetFromMap(IdentityHashMap<Definition, Boolean>())
        val fieldInitializers = Collections.newSetFromMap(IdentityHashMap<CfirAssignment, Boolean>())
        body.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) = element.acceptChildren(this)

                override fun visitAssignment(assignment: CfirAssignment) {
                    val target =
                        (assignment.lValue as? CfirQualifiedAccessExpression)
                            ?.resolvedAccessSymbolOrNull()
                            ?.initializationSymbol()
                            ?.let(bySymbol::get)
                    if (target != null && target in pending && assigned.add(target)) {
                        fieldInitializers.add(assignment)
                        target.order = nextOrder++
                        collectUses(target, assignment.globalDependencyRightOperand())
                    } else {
                        visitElement(assignment)
                    }
                }
            },
        )
        definition.order = nextOrder++
        collectUses(definition, constructor, fieldInitializers)
    }

    /** 每个根独立 BFS；函数声明子树按原顺序遍历，只有变量/赋值的纯 lambda 保存槽不执行。 */
    private fun collectUses(
        definition: Definition,
        root: CfirElement,
        fieldInitializers: Set<CfirAssignment> = emptySet(),
    ) {
        val queue = ArrayDeque<CfirElement>()
        val visited = Collections.newSetFromMap(IdentityHashMap<CfirElement, Boolean>())
        queue.add(root)

        fun callable(
            access: CfirQualifiedAccessExpression,
            mode: InitializationAccessMode,
        ) {
            val function = access.resolvedInitializationCallableOrNull(mode) ?: return
            if (function.status.isUnsafe || function.status.isForeign || function.exportFacts.isImported) return
            queue.add(function)
        }

        fun read(access: CfirQualifiedAccessExpression) {
            val symbol = access.resolvedAccessSymbolOrNull()?.initializationSymbol() ?: return
            val targetDeclaration = symbol.cfir
            if (access.explicitReceiver == null &&
                targetDeclaration is CfirCallableDeclaration &&
                (targetDeclaration.exportFacts.isImported || targetDeclaration.status.isForeign)
            ) {
                return
            }
            val target = bySymbol[symbol] ?: return
            val source = access.calleeReference.source ?: access.source
            val name = access.calleeReference.referenceNameOrNull() ?: target.name
            definition.uses += Use(target, source, name)
        }
        val visitor =
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) = element.acceptChildren(this)

                override fun visitFunction(function: CfirFunction) {
                    if (function.status.isUnsafe || function.status.isForeign || function.exportFacts.isImported) return
                    if (function is CfirConstructor && !function.status.isStatic) {
                        val owner = function.symbol.getContainingClass()?.cfir
                        if (owner is CfirClass || owner is CfirStruct) {
                            (owner as CfirClassDeclaration)
                                .declarations
                                .filterIsInstance<CfirFieldVariable>()
                                .filter { !it.status.isStatic }
                                .forEach(queue::add)
                        }
                    }
                    // Native FuncParam assignment/desugar 先于正文；CFIR 的普通 visitor 次序不同。
                    function.typeParameters.forEach { it.accept(this) }
                    function.valueParameters.forEach { it.accept(this) }
                    function.returnTypeRef.accept(this)
                    function.body?.accept(this)
                }

                override fun visitNamedFunction(namedFunction: CfirNamedFunction) = visitFunction(namedFunction)

                override fun visitConstructor(constructor: CfirConstructor) = visitFunction(constructor)

                override fun visitAnonymousFunction(anonymousFunction: CfirAnonymousFunction) = visitFunction(anonymousFunction)

                override fun visitPropertyAccessor(propertyAccessor: CfirPropertyAccessor) = visitFunction(propertyAccessor)

                override fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression) {
                    visitFunction(anonymousFunctionExpression.anonymousFunction)
                }

                override fun visitVariable(variable: CfirVariable) {
                    val initializer = variable.initializer ?: return
                    if (!variable.isOrdinaryBinding() || initializer !is CfirAnonymousFunctionExpression) queue.add(initializer)
                }

                override fun visitPatternVariable(patternVariable: CfirPatternVariable) = visitVariable(patternVariable)

                override fun visitFieldVariable(fieldVariable: CfirFieldVariable) = visitVariable(fieldVariable)

                override fun visitValueParameter(valueParameter: CfirValueParameter) {
                    valueParameter.returnTypeRef.accept(this)
                    valueParameter.defaultValue?.accept(this)
                    valueParameter.ownedDefaultParameterHelper?.let(::visitFunction)
                }

                override fun visitAssignment(assignment: CfirAssignment) {
                    val right = assignment.globalDependencyRightOperand()
                    // 首次字段赋值的 RHS 已属于独立字段根，不能再次归入 static init 根。
                    if (assignment !in fieldInitializers && right !is CfirAnonymousFunctionExpression) queue.add(right)
                    when (val target = assignment.lValue) {
                        is CfirQualifiedAccessExpression -> {
                            callable(target, InitializationAccessMode.WRITE_TARGET)
                            target.forEachInitializationReceiver { it.accept(this) }
                        }

                        is CfirSubscriptExpression -> {
                            // Native 检查已降低的 set 调用；CFIR 保留源码下标，依赖仍消费实际地址与所选调用。
                            target.receiver.accept(this)
                            target.indices.forEach { it.accept(this) }
                            if (assignment.isCompound) target.resolvedGetCall?.let { callable(it, InitializationAccessMode.READ) }
                            target.resolvedSetCall?.let { callable(it, InitializationAccessMode.WRITE_TARGET) }
                        }

                        else -> {
                            Unit
                        }
                    }
                }

                override fun visitIncrementDecrementExpression(incrementDecrementExpression: CfirIncrementDecrementExpression) {
                    incrementDecrementExpression.resolvedAssignment?.accept(this)
                }

                override fun visitFunctionCall(functionCall: CfirFunctionCall) {
                    callable(functionCall, InitializationAccessMode.READ)
                    functionCall.forEachInitializationReceiver { it.accept(this) }
                    functionCall.argumentList.arguments.forEach { it.accept(this) }
                }

                override fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression) {
                    read(qualifiedAccessExpression)
                    callable(qualifiedAccessExpression, InitializationAccessMode.READ)
                    qualifiedAccessExpression.forEachInitializationReceiver { it.accept(this) }
                }

                override fun visitNamedAccessExpression(namedAccessExpression: CfirNamedAccessExpression) =
                    visitQualifiedAccessExpression(namedAccessExpression)

                override fun visitSubscriptExpression(subscriptExpression: CfirSubscriptExpression) {
                    subscriptExpression.receiver.accept(this)
                    subscriptExpression.indices.forEach { it.accept(this) }
                    subscriptExpression.resolvedGetCall?.let { callable(it, InitializationAccessMode.READ) }
                }
            }
        while (queue.isNotEmpty()) {
            val element = queue.removeFirst()
            if (!visited.add(element)) continue
            if (element is CfirDeclaration && element !is CfirAnonymousFunction) {
                element.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
            }
            element.accept(visitor)
        }
    }

    private fun addDefinitionOrderEdges(files: List<CfirFile>) {
        for (file in files) {
            var previous: Definition? = null
            for (declaration in file.declarations) {
                val variable = declaration as? CfirVariable ?: continue
                if (!variable.isOrdinaryBinding()) continue
                val symbol =
                    if (variable is CfirPatternVariable) {
                        variable.pattern
                            .bindingVariables()
                            .single()
                            .symbol
                    } else {
                        variable.symbol
                    }
                val current = bySymbol[symbol.initializationSymbol()] ?: continue
                previous?.let { current.uses += Use(it, null, it.name) }
                previous = current
            }
        }
    }

    private class Frame(
        val definition: Definition,
        var nextUse: Int = 0,
    )

    /** 显式栈保留官方 DFS 的节点/边顺序，避免包级长依赖链耗尽 JVM 调用栈。 */
    private fun firstCycle(orderedDefinitions: List<Definition>): Use? {
        val stack = ArrayDeque<Frame>()
        for (definition in orderedDefinitions) {
            if (definition.color != Color.WHITE) continue
            definition.color = Color.GRAY
            stack.addLast(Frame(definition))
            while (stack.isNotEmpty()) {
                val frame = stack.last()
                if (frame.nextUse == frame.definition.uses.size) {
                    frame.definition.color = Color.BLACK
                    stack.removeLast()
                    continue
                }
                val edge = frame.definition.uses[frame.nextUse++]
                when (edge.target.color) {
                    Color.GRAY -> {
                        return edge
                    }

                    Color.BLACK -> {
                        Unit
                    }

                    Color.WHITE -> {
                        edge.target.color = Color.GRAY
                        stack.addLast(Frame(edge.target))
                    }
                }
            }
        }
        return null
    }

    private fun sourceFile(source: CjSourceElement): CfirFile? =
        sourceFiles.firstOrNull { file ->
            val fileSource = file.source ?: return@firstOrNull false
            if (fileSource is CjPsiSourceElement && source is CjPsiSourceElement) {
                fileSource.psi.containingFile === source.psi.containingFile
            } else {
                fileSource.treeStructure === source.treeStructure
            }
        }

    /** 普通绑定仍由 PatternVariable 承载；语法根种类才决定 native VAR_DECL 与模式声明。 */
    private fun CfirDeclaration.isOrdinaryBinding(): Boolean =
        when (this) {
            is CfirPatternVariable -> {
                when (val root = pattern) {
                    is CfirBindingPattern -> {
                        root.nestedPattern == null
                    }

                    is CfirVarOrEnumPattern -> {
                        true
                    }

                    is CfirTypePattern -> {
                        root.nestedPattern is CfirBindingPattern &&
                            (root.nestedPattern as CfirBindingPattern).nestedPattern == null
                    }

                    else -> {
                        false
                    }
                }
            }

            is CfirVariable -> {
                true
            }

            else -> {
                false
            }
        }

    /** Native 内建复合运算恢复原 RHS；重载保留脱糖调用，不能在包图额外收内建左读。 */
    private fun CfirAssignment.globalDependencyRightOperand(): CfirExpression {
        val call = rValue as? CfirFunctionCall ?: return rValue
        if (!isCompound || call.origin != CfirFunctionCallOrigin.Operator) return rValue
        return call.argumentList.arguments.single()
    }
}
