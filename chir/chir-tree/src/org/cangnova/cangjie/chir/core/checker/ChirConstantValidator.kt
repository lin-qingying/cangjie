package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirUnwindTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirCustomTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirPropertyDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstantExpression
import org.cangnova.cangjie.chir.core.expression.ChirFieldExpression
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstructorDelegationExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirCStringType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirType
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirValue

/** Target-independent checks for the new typed constant model. Legacy literals remain migration-only. */
object ChirConstantValidator {
    fun validate(pkg: ChirPackage): List<ChirValidationIssue> {
        val declarations = pkg.allDeclarations
        val typeOwners = declarations.filterIsInstance<ChirCustomTypeDeclaration>().associateBy { it.semanticId }
        val importedTypeIds = pkg.importedTypeDefinitions.mapTo(hashSetOf()) { it.semanticId }
        val staticFields = declarations.filterIsInstance<ChirVariableDeclaration>().filter { it.staticOwnerId != null }
        fun canonicalStaticField(field: ChirVariableDeclaration): Boolean {
            val owner = typeOwners[field.staticOwnerId]
            return owner != null && owner.semanticId !in importedTypeIds &&
                (owner is ChirClassDeclaration || owner is ChirStructDeclaration || owner is ChirEnumDeclaration) &&
                field !is ChirPropertyDeclaration &&
                owner.memberDeclarations.any { it == field } &&
                (owner !is ChirStructDeclaration || owner.fieldDeclarations.none { it.semanticId == field.semanticId })
        }
        val globals =
            (
                pkg.members.globalVariables + pkg.members.importedVariables + staticFields.filter(::canonicalStaticField) +
                    pkg.modules.flatMap { it.declarations.filterIsInstance<ChirVariableDeclaration>() }
            ).associateBy { it.semanticId }
        val checker = Checker(declarations, globals, pkg.members.importedVariables.mapTo(hashSetOf()) { it.semanticId })
        // Both package globals and type-owned static fields share the package's
        // execution schedule. Instance storage must never enter that schedule.
        val packageGlobals = (pkg.members.globalVariables + staticFields.filter(::canonicalStaticField)).associateBy { it.semanticId }
        for (field in staticFields) {
            if (!canonicalStaticField(field) || field in pkg.members.globalVariables ||
                field in pkg.members.importedVariables || pkg.modules.any { field in it.declarations }
            ) {
                checker.error(field.semanticId, "INVALID_STATIC_FIELD_OWNER", "static field must have one canonical local type owner and no instance layout slot")
            }
        }
        declarations.forEach { declaration ->
            when (declaration) {
                is ChirVariableDeclaration -> {
                    checker.initializer(declaration)
                }

                is ChirFunctionDeclaration -> {
                    if (declaration.semanticId == pkg.packageInitFunctionId) {
                        checker.validateInitializationFlow(declaration)
                    }
                    declaration.parameters.forEach {
                        if (it.staticOwnerId != null) checker.error(it.semanticId, "INVALID_STATIC_FIELD_OWNER", "parameter cannot own static storage")
                        if (it.initializer !=
                            null
                        ) {
                            checker.error(it.semanticId, "INVALID_STATIC_INITIALIZER", "parameter cannot have a static initializer")
                        }
                    }
                    declaration.blocks.forEach { block ->
                        block.expressions.forEach { expression ->
                            if (expression is ChirGlobalInitializeExpression) {
                                val target = packageGlobals[expression.target]
                                val invalid =
                                    declaration.semanticId != pkg.packageInitFunctionId ||
                                        target == null || target in pkg.members.importedVariables ||
                                        target.initializer != null ||
                                        target.attributes.any { it.key == "initializer" } ||
                                        target.type != expression.value.type
                                if (invalid) {
                                    checker.error(
                                        expression.semanticId,
                                        "INVALID_GLOBAL_INITIALIZATION",
                                        "runtime initialization requires unique package or type-owned static storage, matching value type and package init owner",
                                    )
                                }
                                if (declaration.parameters.isNotEmpty() ||
                                    declaration.returnType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
                                ) {
                                    checker.error(
                                        expression.semanticId,
                                        "INVALID_GLOBAL_INITIALIZATION",
                                        "initializer must be parameterless Unit",
                                    )
                                }
                            }
                            val operands =
                                when (expression) {
                                    is ChirGlobalInitializeExpression -> listOf(expression.value)
                                    is ChirInstanceInitializeExpression -> listOf(expression.value)
                                    is ChirConstructorDelegationExpression -> expression.arguments
                                    is ChirObjectConstructExpression -> expression.arguments
                                    is ChirUnaryExpression -> listOf(expression.operand)
                                    is ChirBinaryExpression -> listOf(expression.left, expression.right)
                                    is ChirMemoryExpression -> listOfNotNull(expression.address, expression.value)
                                    is ChirCallExpression -> listOf(expression.callee) + expression.arguments
                                    is ChirConstantExpression -> listOf(expression.value)
                                    is ChirTupleExpression -> expression.elements
                                    is ChirFieldExpression -> listOf(expression.base)
                                    is ChirOtherExpression -> expression.operands
                                    else -> emptyList()
                                }
                            operands.forEach(checker::value)
                        }
                        when (val terminator = block.terminator) {
                            is ChirReturnTerminator -> terminator.returnValue?.let(checker::value)
                            is ChirConditionalBranchTerminator -> checker.value(terminator.condition)
                            is ChirThrowTerminator -> checker.value(terminator.exceptionValue)
                        }
                    }
                }

                else -> {
                    Unit
                }
            }
        }
        return checker.issues
    }

    private class Checker(
        declarations: List<ChirDeclaration>,
        private val globals: Map<ChirSemanticId, ChirVariableDeclaration>,
        private val imported: Set<ChirSemanticId>,
    ) {
        val issues = mutableListOf<ChirValidationIssue>()
        private val functions = declarations.filterIsInstance<ChirFunctionDeclaration>().associateBy { it.semanticId }
        private val structs = declarations.filterIsInstance<ChirStructDeclaration>().groupBy { it.typeDeclarationId }

        fun error(
            id: ChirSemanticId,
            code: String,
            message: String,
        ) {
            issues += ChirValidationIssue(code, ChirValidationSeverity.ERROR, message, id)
        }

        /**
         * Declaration initializers are single-execution operations, not unique
         * syntactic instruction sites. Mutually exclusive branches may each
         * initialize the same storage. Every normal completion must initialize
         * it, and no reachable path may execute a second initialization.
         */
        fun validateInitializationFlow(function: ChirFunctionDeclaration) {
            val blocks = function.blocks.associateBy { it.semanticId }
            val targets = function.blocks.flatMap { block ->
                block.expressions.filterIsInstance<ChirGlobalInitializeExpression>().map { it.target }
            }.toSet()
            for (target in targets) {
                val queue = ArrayDeque<Pair<ChirSemanticId, Boolean>>()
                val seen = hashSetOf<Pair<ChirSemanticId, Boolean>>()
                val reported = hashSetOf<ChirSemanticId>()
                val entry = function.entryBlockId ?: return
                queue.add(entry to false)

                fun report(id: ChirSemanticId, message: String) {
                    if (reported.add(id)) error(id, "INVALID_GLOBAL_INITIALIZATION", message)
                }

                while (queue.isNotEmpty()) {
                    val state = queue.removeFirst()
                    if (!seen.add(state)) continue
                    val block = blocks[state.first] ?: continue
                    var initialized = state.second
                    for (expression in block.expressions) {
                        when (expression) {
                            is ChirGlobalInitializeExpression -> if (expression.target == target) {
                                if (initialized) {
                                    report(expression.semanticId, "storage initialization may execute more than once: $target")
                                }
                                initialized = true
                            }
                            is ChirMemoryExpression -> if (!initialized &&
                                expression.operation == "load" &&
                                (expression.address as? ChirGlobalValue)?.semanticId == target
                            ) {
                                report(expression.semanticId, "storage read precedes runtime initialization: $target")
                            }
                            else -> Unit
                        }
                    }
                    val successors = when (val terminator = block.terminator) {
                        is ChirBranchTerminator -> listOf(terminator.targetBlockId)
                        is ChirConditionalBranchTerminator ->
                            listOf(terminator.trueTargetBlockId, terminator.falseTargetBlockId)
                        is ChirUnwindTerminator -> listOf(terminator.targetBlockId)
                        is ChirThrowTerminator ->
                            listOfNotNull(terminator.unwindTargetBlockId) + terminator.catchDispatches.map { it.catchBlockId }
                        is ChirReturnTerminator -> {
                            if (!initialized) {
                                report(terminator.semanticId, "normal completion can skip storage initialization: $target")
                            }
                            emptyList()
                        }
                        else -> emptyList()
                    }
                    successors.forEach { queue.add(it to initialized) }
                }
            }
        }

        fun initializer(declaration: ChirVariableDeclaration) {
            val initializer = declaration.initializer ?: return
            val id = declaration.semanticId
            if (id in imported) error(id, "INVALID_STATIC_INITIALIZER", "imported variable cannot have an initializer")
            if (initializer.type !=
                declaration.type
            ) {
                error(id, "INVALID_STATIC_INITIALIZER", "initializer type differs from declaration type")
            }
            if (declaration.attributes.filterIsInstance<ChirStringAttribute>().any { it.key == "initializer" }) {
                error(id, "INVALID_STATIC_INITIALIZER", "typed and legacy initializer cannot coexist")
            }
            constant(initializer, id, "initializer", 0)
        }

        fun value(value: ChirValue) {
            if (value is ChirConstantValue && value.constant !is ChirConstant.LegacyText) {
                constant(ChirTypedConstant(value.type, value.constant), value.semanticId, "constant", 0)
            }
        }

        private fun constant(
            value: ChirTypedConstant,
            id: ChirSemanticId,
            path: String,
            depth: Int,
        ) {
            fun invalid(message: String) = error(id, "INVALID_TYPED_CONSTANT", "$path: $message")
            if (depth > 64) {
                invalid("constant nesting exceeds limit")
                return
            }
            val type = (value.type as? ChirResolvedTypeRef)?.type
            if (type == ChirPrimitiveType.UNIT && value.constant == ChirConstant.Zero) return
            if (type == null || type in setOf(ChirPrimitiveType.VOID, ChirPrimitiveType.UNIT, ChirPrimitiveType.NOTHING)) {
                invalid("constant requires a resolved value type")
                return
            }
            when (val constant = value.constant) {
                is ChirConstant.Integer -> {
                    val range = integerWidth(type)
                    if (range == null) {
                        invalid("integer constant requires integer type")
                    } else {
                        val (width, signed) = range
                        val number = constant.value
                        // Native-sized values are checked against the widest supported target here;
                        // narrower target limits are checked during target lowering.
                        if ((signed && number.bitLength() >= width) ||
                            (!signed && (number.signum() < 0 || number.bitLength() > width))
                        ) {
                            invalid("integer constant outside declared type range")
                        }
                    }
                }

                is ChirConstant.Float16 -> {
                    if (type != ChirPrimitiveType.FLOAT16) invalid("Float16 payload type mismatch")
                }

                is ChirConstant.Float32 -> {
                    if (type != ChirPrimitiveType.FLOAT32) invalid("Float32 payload type mismatch")
                }

                is ChirConstant.Float64 -> {
                    if (type != ChirPrimitiveType.FLOAT64) invalid("Float64 payload type mismatch")
                }

                is ChirConstant.Bool -> {
                    if (type != ChirPrimitiveType.BOOL) invalid("Bool payload type mismatch")
                }

                is ChirConstant.Rune -> {
                    if (type != ChirPrimitiveType.RUNE) invalid("Rune payload type mismatch")
                }

                is ChirConstant.Text -> {
                    if (type != ChirCStringType &&
                        !(type is ChirStructType && type.declarationId == ChirTypeDeclarationId("std.core", "String") && type.typeArguments.isEmpty()) &&
                        !(type is ChirNamedType && type.renderName in setOf("String", "std.core.String") && type.typeArguments.isEmpty())
                    ) {
                        invalid("text payload requires String or CString")
                    }
                }

                ChirConstant.Null -> {
                    if (type !is ChirCPointerType &&
                        type != ChirCStringType
                    ) {
                        invalid("null requires a nullable pointer type")
                    }
                }

                ChirConstant.Zero -> {
                    Unit
                }

                is ChirConstant.LegacyText -> {
                    invalid("legacy text is not permitted inside a typed constant")
                }

                is ChirConstant.Aggregate -> {
                    val expected =
                        when (type) {
                            is ChirTupleType -> {
                                type.elementTypes
                            }

                            is ChirRawArrayType -> {
                                invalid("RawArray has runtime length; fixed aggregate constants require VArray")
                                return
                            }

                            is ChirVArrayType -> {
                                if (type.size != constant.elements.size.toLong()) {
                                    invalid("VArray requires a matching fixed length")
                                    return
                                }
                                List(constant.elements.size) { type.elementType }
                            }

                            is ChirStructType -> {
                                val declared = structs[type.declarationId]?.singleOrNull()?.fieldDeclarations?.map { it.type }
                                if (type.typeArguments.isNotEmpty() || (declared == null && type.fieldTypes.isEmpty()) ||
                                    (declared != null && type.fieldTypes.isNotEmpty() && declared != type.fieldTypes)
                                ) {
                                    invalid("missing or conflicting concrete struct fields")
                                    return
                                }
                                declared ?: type.fieldTypes
                            }

                            is ChirEnumType -> {
                                // 无载荷枚举的聚合常量只保存一个有效的 Int32 构造器序号。
                                val tag = constant.elements.singleOrNull()?.constant as? ChirConstant.Integer
                                if (type.typeArguments.isNotEmpty() || type.cases.any { it.payloadTypes.isNotEmpty() } ||
                                    tag == null || tag.value.signum() < 0 || tag.value >= type.cases.size.toBigInteger()) {
                                    invalid("invalid payload-free enum tag")
                                    return
                                }
                                listOf(ChirResolvedTypeRef(ChirPrimitiveType.INT32))
                            }

                            is ChirBoxType -> {
                                listOf(type.boxedType)
                            }

                            else -> {
                                invalid("aggregate requires tuple, fixed array, concrete struct or box")
                                return
                            }
                        }
                    if (expected.size != constant.elements.size) {
                        invalid("aggregate element count mismatch")
                        return
                    }
                    constant.elements.forEachIndexed { index, child ->
                        if (child.type != expected[index]) invalid("element $index type mismatch")
                        constant(child, id, "$path[$index]", depth + 1)
                    }
                }

                is ChirConstant.SymbolAddress -> {
                    when (constant.kind) {
                        ChirConstantSymbolKind.GLOBAL -> {
                            val declaration = globals[constant.target]
                            val pointee =
                                when (type) {
                                    is ChirCPointerType -> type.pointeeType
                                    is ChirRefType -> type.referencedType
                                    else -> null
                                }
                            if (declaration == null || pointee != declaration.type ||
                                (type is ChirRefType && type.mutable && !declaration.mutable)
                            ) {
                                invalid("global address target or reference type mismatch")
                            }
                        }

                        ChirConstantSymbolKind.FUNCTION -> {
                            val declaration = functions[constant.target]
                            val signature =
                                when (type) {
                                    is ChirFunctionType -> type
                                    is ChirCPointerType -> (type.pointeeType as? ChirResolvedTypeRef)?.type as? ChirFunctionType
                                    else -> null
                                }
                            if (declaration == null || signature == null || signature.receiverType != null ||
                                signature.parameterTypes != declaration.parameters.map { it.type } ||
                                signature.returnType != declaration.returnType
                            ) {
                                invalid("function address target or signature mismatch")
                            }
                        }
                    }
                }
            }
        }

        private fun integerWidth(type: ChirType): Pair<Int, Boolean>? =
            when (type) {
                ChirPrimitiveType.INT8 -> 8 to true
                ChirPrimitiveType.INT16 -> 16 to true
                ChirPrimitiveType.INT32 -> 32 to true
                ChirPrimitiveType.INT64, ChirPrimitiveType.INT_NATIVE -> 64 to true
                ChirPrimitiveType.UINT8 -> 8 to false
                ChirPrimitiveType.UINT16 -> 16 to false
                ChirPrimitiveType.UINT32 -> 32 to false
                ChirPrimitiveType.UINT64, ChirPrimitiveType.UINT_NATIVE -> 64 to false
                else -> null
            }
    }
}
