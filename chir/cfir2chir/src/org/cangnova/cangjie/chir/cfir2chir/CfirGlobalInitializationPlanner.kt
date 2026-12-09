package org.cangnova.cangjie.chir.cfir2chir

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirConstantValueExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirTupleLiteral
import org.cangnova.cangjie.cfir.patterns.wholeValueBindingOrNull
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.unwrapFakeOverridesOrDelegated
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Produces deterministic package initialization order.
 *
 * Within a source file declaration order is a language-level sequencing edge.
 * Across files, explicit global reads form dependency edges and may move a
 * dependency before its consumer. Cycles are rejected rather than emitted as
 * order-dependent runtime behavior.
 */
internal object CfirGlobalInitializationPlanner {
    private data class Entry(
        val step: Cfir2ChirInitializationStep,
        val initializedSymbols: List<CfirBasedSymbol<*>>,
        val fileIndex: Int,
        val declarationIndex: Int,
    )

    fun plan(files: List<org.cangnova.cangjie.cfir.declarations.CfirFile>): List<Cfir2ChirInitializationStep> {
        val entries = mutableListOf<Entry>()
        files.forEachIndexed { fileIndex, file ->
            var declarationIndex = 0

            fun add(step: Cfir2ChirInitializationStep, symbols: List<CfirBasedSymbol<*>>) {
                entries += Entry(step, symbols, fileIndex, declarationIndex++)
            }

            fun addField(variable: CfirVariable) {
                variable.initializer?.takeIf(::isRuntimeExpression)?.let { expression ->
                    add(
                        Cfir2ChirGlobalInitializer(
                            Cfir2ChirIds.declarationId(variable.symbol), expression, variable.returnTypeRef,
                        ),
                        listOf(variable.symbol),
                    )
                }
            }

            fun collect(declaration: CfirDeclaration) {
                when (declaration) {
                    is CfirFieldVariable -> if (declaration.isPackageGlobal()) addField(declaration)
                    is CfirPatternVariable -> if (declaration.isPackageGlobal()) {
                        val binding = declaration.pattern.wholeValueBindingOrNull()
                        if (declaration.initializer != null && binding == null) {
                            throw Cfir2ChirConversionException(
                                "runtime initialization of destructuring global patterns requires explicit tuple binding lowering",
                                declaration,
                            )
                        }
                        binding?.let(::addField)
                    }
                    is CfirClassLikeDeclaration -> {
                        if (declaration !is CfirClass && declaration !is CfirStruct && declaration !is CfirEnum) return
                        val fields = declaration.declarations.filterIsInstance<CfirFieldVariable>()
                            .filter { it.status.isStatic && !it.isLocal }
                        for (member in declaration.declarations) {
                            when {
                                member is CfirFieldVariable && member in fields -> addField(member)
                                member is CfirClassLikeDeclaration -> collect(member)
                            }
                        }
                        val blocks = declaration.declarations.filterIsInstance<CfirConstructor>().filter { it.status.isStatic }
                        if (blocks.size > 1) {
                            throw Cfir2ChirConversionException("multiple static initializer blocks", declaration)
                        }
                        blocks.singleOrNull()?.let { initializer ->
                            val body = initializer.body
                                ?: throw Cfir2ChirConversionException("static initializer must have a body", initializer)
                            if (initializer.valueParameters.isNotEmpty()) {
                                throw Cfir2ChirConversionException("static initializer cannot have parameters", initializer)
                            }
                            val ownerId = Cfir2ChirIds.declarationId(declaration.symbol)
                            add(
                                Cfir2ChirStaticInitializer(
                                    Cfir2ChirIds.generatedId("static_init", ownerId, 0), ownerId, body,
                                ),
                                fields.filter { it.initializer == null }.map { it.symbol },
                            )
                        }
                    }
                    else -> Unit
                }
            }
            file.declarations.forEach(::collect)
        }
        if (entries.isEmpty()) return emptyList()

        val bySymbol = mutableMapOf<CfirBasedSymbol<*>, Entry>()
        for (entry in entries) {
            for (symbol in entry.initializedSymbols) {
                if (bySymbol.put(symbol, entry) != null) {
                    throw Cfir2ChirConversionException("duplicate static/global initializer symbol in package")
                }
            }
        }
        val dependencies =
            entries.associateWith { entry ->
                collectDependencies(entry.step.expression, bySymbol).toMutableSet().apply {
                    // A static block can read its own fields after initializing them.
                    // CFIR verifies definite assignment within the block; only external
                    // initialization dependencies are scheduling edges here.
                    if (entry.step is Cfir2ChirStaticInitializer) remove(entry)
                }
            }

        // Preserve declaration order within each file, including variables whose
        // own initializer is static: only runtime entries participate in execution.
        entries.groupBy { it.fileIndex }.values.forEach { fileEntries ->
            val ordered = fileEntries.sortedBy { it.declarationIndex }
            ordered.zipWithNext().forEach { (previous, current) ->
                dependencies.getValue(current).add(previous)
            }
        }

        val state = mutableMapOf<Entry, Int>()
        val result = mutableListOf<Entry>()

        fun visit(entry: Entry) {
            when (state[entry]) {
                1 -> throw Cfir2ChirConversionException(
                    "cyclic runtime global initialization dependency at ${entry.step.target.value}",
                    entry.step.expression,
                )

                2 -> return
            }
            state[entry] = 1
            dependencies
                .getValue(entry)
                .sortedWith(compareBy<Entry>({ it.fileIndex }, { it.declarationIndex }))
                .forEach(::visit)
            state[entry] = 2
            result += entry
        }
        entries.sortedWith(compareBy<Entry>({ it.fileIndex }, { it.declarationIndex })).forEach(::visit)
        return result.map { it.step }
    }

    private fun isRuntimeExpression(expression: CfirExpression): Boolean =
        expression !is CfirLiteralExpression && expression !is CfirConstantValueExpression

    private fun CfirFieldVariable.isPackageGlobal(): Boolean = !isLocal && symbol.callableId.classId == null

    private fun CfirPatternVariable.isPackageGlobal(): Boolean = !isLocal && symbol.callableId.classId == null

    private fun collectDependencies(
        root: CfirElement,
        globals: Map<CfirBasedSymbol<*>, Entry>,
    ): Set<Entry> {
        val result = linkedSetOf<Entry>()
        val visitedFunctions = Collections.newSetFromMap(IdentityHashMap<CfirFunction, Boolean>())
        lateinit var visitor: CfirVisitorVoid

        fun visitFunction(function: CfirFunction?) {
            if (function == null || !visitedFunctions.add(function)) return
            function.body?.accept(visitor, null)
        }

        fun symbolOf(access: CfirQualifiedAccessExpression): CfirBasedSymbol<*>? =
            when (val reference = access.calleeReference) {
                is CfirResolvedNamedReference -> reference.resolvedSymbol
                is CfirResolvedErrorReference -> reference.resolvedSymbol
                is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol
                else -> null
            }

        fun callable(
            symbol: CfirBasedSymbol<*>?,
            read: Boolean,
        ): CfirFunction? =
            when (symbol) {
                is CfirFunctionSymbol<*> -> {
                    if (symbol.isBound) {
                        symbol.unwrapSubstitutionOverrides().unwrapFakeOverridesOrDelegated().cfir as? CfirFunction
                    } else {
                        null
                    }
                }

                is CfirPropertySymbol -> {
                    if (symbol.isBound) {
                        val property = symbol.unwrapSubstitutionOverrides().unwrapFakeOverridesOrDelegated().cfir
                        if (read) property.getter else property.setter
                    } else {
                        null
                    }
                }

                is CfirPropertyAccessorSymbol -> {
                    if (symbol.isBound && read == symbol.isGetter) {
                        val property =
                            symbol.propertySymbol
                                .unwrapSubstitutionOverrides()
                                .unwrapFakeOverridesOrDelegated()
                                .cfir
                        if (read) property.getter else property.setter
                    } else {
                        null
                    }
                }

                else -> {
                    null
                }
            }

        visitor =
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    element.acceptChildren(this, null)
                }

                override fun visitFunction(function: CfirFunction) = Unit

                override fun visitProperty(property: org.cangnova.cangjie.cfir.declarations.CfirProperty) = Unit

                override fun visitAnonymousFunctionExpression(expression: CfirAnonymousFunctionExpression) = Unit

                override fun visitAssignment(assignment: CfirAssignment) {
                    assignment.rValue.accept(this, null)
                    visitWriteTarget(assignment.lValue)
                }

                override fun visitFunctionCall(functionCall: CfirFunctionCall) {
                    val target = symbolOf(functionCall)?.let { callable(it, read = true) }
                    visitFunction(target)
                    val explicit = functionCall.explicitReceiver
                    if (explicit is CfirAnonymousFunctionExpression) {
                        visitFunction(explicit.anonymousFunction)
                    } else {
                        explicit?.accept(this, null)
                    }
                    functionCall.dispatchReceiver?.accept(this, null)
                    functionCall.argumentList.arguments.forEach { it.accept(this, null) }
                }

                override fun visitQualifiedAccessExpression(expression: CfirQualifiedAccessExpression) {
                    visitAccess(expression, read = true)
                }

                override fun visitNamedAccessExpression(expression: org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression) {
                    visitAccess(expression, read = true)
                }

                private fun visitWriteTarget(target: CfirExpression) {
                    when (target) {
                        is CfirQualifiedAccessExpression -> visitAccess(target, read = false)
                        is CfirTupleLiteral -> target.elements.forEach(::visitWriteTarget)
                        else -> target.accept(this, null)
                    }
                }

                private fun visitAccess(
                    access: CfirQualifiedAccessExpression,
                    read: Boolean,
                ) {
                    access.explicitReceiver?.accept(this, null)
                    access.dispatchReceiver?.accept(this, null)
                    val symbol = symbolOf(access)
                    if (read) globals[symbol]?.let(result::add)
                    visitFunction(callable(symbol, read))
                }
            }
        root.accept(visitor, null)
        return result
    }
}

/** Executable steps in the canonical package initialization schedule. */
internal sealed interface Cfir2ChirInitializationStep {
    val target: ChirSemanticId
    val expression: CfirExpression
}

internal data class Cfir2ChirGlobalInitializer(
    override val target: ChirSemanticId,
    override val expression: CfirExpression,
    val expectedType: CfirTypeRef,
) : Cfir2ChirInitializationStep

internal data class Cfir2ChirStaticInitializer(
    override val target: ChirSemanticId,
    val owner: ChirSemanticId,
    override val expression: CfirBlock,
) : Cfir2ChirInitializationStep
