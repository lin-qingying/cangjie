package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstantExpression
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirValue
import org.cangnova.cangjie.chir.core.testkit.ChirTestFixtures
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OfficialStdxChirPackageImporterTest {
    /**
     * Stdx fixture 没有类成员；这里复用其真实 Function 签名，验证 abstract 表角色。
     * ABSTRACT 位表示本地无函数体声明，不能把它改成 imported Function。
     */
    @Test
    fun `imports local abstract Function signature without body or imported status`() {
        val source = currentStdxSemanticPackage()
        val function = source.values.single {
            it.table.schemaType == "Function" && it.table.globalSourceName() == "codec"
        }
        val abstractFunction = function.withAbstractAttribute().let { indexed ->
            indexed.copy(
                table = indexed.table.copy(
                    fields = indexed.table.fields + (
                        "body" to OfficialStdxChirSemanticValue.Reference(OfficialStdxChirTableDomain.VALUE, 0L)
                        ),
                ),
            )
        }
        val abstractPackage = source.copyWithValues(
            values = source.values.map { if (it.id == function.id) abstractFunction else it },
            metadata = source.metadata.copy(packageInitFunctionId = 0u, packageLiteralInitFunctionId = 0u),
        )

        val imported = DefaultOfficialStdxChirPackageImporter().importPackage(
            semanticPackage = abstractPackage,
            packageSemanticId = ChirSemanticId("test:official-stdx-local-abstract-signature"),
        )
        val importedFunction = imported.modules.flatMap { it.declarations }
            .filterIsInstance<DefaultChirFunctionDeclaration>().single { it.name == "codec" }
        val parameterCount = (function.table.fields.getValue("params") as OfficialStdxChirSemanticValue.Sequence).values.size

        assertTrue(importedFunction.isAbstract)
        assertTrue(ChirBooleanAttribute("abstract", true) in importedFunction.attributes)
        assertEquals(false, importedFunction.hasBody)
        assertEquals(false, importedFunction.isImported)
        assertEquals(null, importedFunction.entryBlockId)
        assertTrue(importedFunction.blocks.isEmpty())
        assertEquals(parameterCount, importedFunction.parameters.size)
        assertTrue(DefaultChirValidator().validatePackage(imported).issues.isEmpty())
    }

    /** ABSTRACT 的本地 Function 不能保留非零函数体引用，即使该引用原本指向合法 BlockGroup。 */
    @Test
    fun `rejects local abstract Function with a body reference`() {
        val source = currentStdxSemanticPackage()
        val function = source.values.single {
            it.table.schemaType == "Function" && it.table.globalSourceName() == "codec"
        }
        val body = function.table.fields.getValue("body") as OfficialStdxChirSemanticValue.Reference
        assertTrue(body.id != 0L)
        val abstractFunction = function.withAbstractAttribute()
        val malformedPackage = source.copyWithValues(
            source.values.map { if (it.id == function.id) abstractFunction else it },
        )

        val error = assertThrows(OfficialStdxChirImportException::class.java) {
            DefaultOfficialStdxChirPackageImporter().importPackage(
                semanticPackage = malformedPackage,
                packageSemanticId = ChirSemanticId("test:official-stdx-abstract-with-body"),
            )
        }

        assertTrue(error.message.orEmpty().contains("abstract Function"))
        assertTrue(error.message.orEmpty().contains("must not have a body"))
    }

    /** 官方 AttributeInfo.h 的 ABSTRACT 使用第 4 位，其余真实声明属性保持不变。 */
    private fun OfficialStdxChirIndexedTable.withAbstractAttribute(): OfficialStdxChirIndexedTable {
        val globalValue = (table.fields.getValue("base") as OfficialStdxChirSemanticValue.Table).value
        val value = (globalValue.fields.getValue("base") as OfficialStdxChirSemanticValue.Table).value
        val base = (value.fields.getValue("base") as OfficialStdxChirSemanticValue.Table).value
        val attributes = ((base.fields.getValue("attributes") as OfficialStdxChirSemanticValue.Scalar).value as Number).toLong()
        val abstractBase = base.copy(
            fields = base.fields + ("attributes" to OfficialStdxChirSemanticValue.Scalar(attributes or (1L shl 4))),
        )
        val abstractValue = value.copy(
            fields = value.fields + ("base" to OfficialStdxChirSemanticValue.Table(abstractBase)),
        )
        val abstractGlobalValue = globalValue.copy(
            fields = globalValue.fields + ("base" to OfficialStdxChirSemanticValue.Table(abstractValue)),
        )
        return copy(
            table = table.copy(fields = table.fields + ("base" to OfficialStdxChirSemanticValue.Table(abstractGlobalValue))),
        )
    }

    @Test
    fun `imports and round trips official constant expression value identities`() {
        val imported = DefaultOfficialStdxChirPackageImporter().importPackage(
            semanticPackage = constantExpressionSemanticPackage(),
            packageSemanticId = ChirSemanticId("test:official-stdx-constant-round-trip"),
        )
        val importedFunctions = imported.modules.flatMap { it.declarations }
            .filterIsInstance<DefaultChirFunctionDeclaration>()
        val importedConstants = importedFunctions.flatMap { it.blocks }
            .flatMap { it.expressions }.filterIsInstance<ChirConstantExpression>()

        assertTrue(importedConstants.isNotEmpty())
        assertTrue(importedConstants.all { it.resultLocalValue?.semanticId != it.value.semanticId })

        val constantByResultId = importedConstants.associateBy { checkNotNull(it.resultLocalValue).semanticId }
        val use = importedFunctions.asSequence().flatMap { function ->
            function.blocks.asSequence().flatMap { block ->
                block.expressions.filterIsInstance<ChirBinaryExpression>().asSequence().mapNotNull { binary ->
                    val consumedResultId = listOf(binary.left.semanticId, binary.right.semanticId)
                        .firstOrNull(constantByResultId::containsKey)
                        ?: return@mapNotNull null
                    val constant = constantByResultId.getValue(consumedResultId)
                    val constantIndex = block.expressions.indexOf(constant)
                    val binaryIndex = block.expressions.indexOf(binary)
                    if (
                        constantIndex < 0 || binaryIndex <= constantIndex ||
                        (constant.resultType as? ChirResolvedTypeRef)?.type !is ChirPrimitiveType ||
                        (binary.resultType as? ChirResolvedTypeRef)?.type !is ChirPrimitiveType
                    ) {
                        return@mapNotNull null
                    }
                    Triple(block, constant, binary)
                }
            }
        }.firstOrNull() ?: error("official fixture has no primitive constant consumed by a binary expression")
        val (sourceBlock, constant, binary) = use
        val constantResultId = checkNotNull(constant.resultLocalValue).semanticId
        fun retainOnlyConstantResult(value: ChirValue, ordinal: Int): ChirValue = when {
            value.semanticId == constantResultId || value is ChirConstantValue -> value
            else -> ChirConstantValue(
                semanticId = ChirSemanticId("test:official-stdx-constant-consumer:other:$ordinal"),
                type = value.type,
                literal = "0",
            )
        }
        val binaryForCodec = binary.copy(
            left = retainOnlyConstantResult(binary.left, 0),
            right = retainOnlyConstantResult(binary.right, 1),
        )
        val functionId = ChirSemanticId("test:official-stdx-constant-consumer")
        val blockId = ChirSemanticId("test:official-stdx-constant-consumer:block")
        val function = DefaultChirFunctionDeclaration(
            semanticId = functionId,
            name = "constantConsumer",
            returnType = binaryForCodec.resultType,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = blockId,
                    name = sourceBlock.name,
                    expressions = listOf(constant, binaryForCodec),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("test:official-stdx-constant-consumer:return"),
                        returnValue = checkNotNull(binaryForCodec.resultLocalValue),
                    ),
                ),
            ),
            entryBlockId = blockId,
        )
        val codecInput = ChirPackage(
            semanticId = ChirSemanticId("test:official-stdx-constant-consumer-package"),
            name = "officialConstantConsumer",
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("test:official-stdx-constant-consumer-module"),
                    name = "constantConsumer",
                    declarations = listOf(function),
                ),
            ),
        )
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(codecInput))
        val restoredConstants = restored.modules.flatMap { it.declarations }
            .filterIsInstance<DefaultChirFunctionDeclaration>()
            .flatMap { it.blocks }
            .flatMap { it.expressions }
            .filterIsInstance<ChirConstantExpression>()
        val restoredBinary = restored.modules.flatMap { it.declarations }
            .filterIsInstance<DefaultChirFunctionDeclaration>()
            .flatMap { it.blocks }
            .flatMap { it.expressions }
            .filterIsInstance<ChirBinaryExpression>()
            .single()
        val consumedValue = listOf(restoredBinary.left, restoredBinary.right)
            .single { it.semanticId == constant.resultLocalValue?.semanticId }

        assertEquals(1, restoredConstants.size)
        assertTrue(restoredConstants.all { it.resultLocalValue?.semanticId != it.value.semanticId })
        assertInstanceOf(org.cangnova.cangjie.chir.core.value.ChirLocalValue::class.java, consumedValue)
        assertTrue(DefaultChirValidator().validatePackage(imported).issues.isEmpty())
    }

    @Test
    fun `rejects ordinary Function without a body instead of importing it as a declaration`() {
        val source = currentStdxSemanticPackage()
        val function = source.values.first { it.table.schemaType == "Function" }
        val malformedFunction = function.copy(
            table = function.table.copy(
                fields = function.table.fields + (
                    "body" to OfficialStdxChirSemanticValue.Reference(
                        OfficialStdxChirTableDomain.VALUE,
                        0L,
                    )
                    ),
            ),
        )
        val malformedPackage = source.copyWithValues(
            source.values.map { if (it.id == function.id) malformedFunction else it },
        )

        val error = assertThrows(OfficialStdxChirImportException::class.java) {
            DefaultOfficialStdxChirPackageImporter().importPackage(
                semanticPackage = malformedPackage,
                packageSemanticId = ChirSemanticId("test:official-stdx-missing-function-body"),
            )
        }

        assertTrue(error.message.orEmpty().contains("not marked imported or abstract"))
    }

    @Test
    fun `rejects ordinary Function with an empty BlockGroup`() {
        val source = currentStdxSemanticPackage()
        val function = source.values.first { it.table.schemaType == "Function" }
        val bodyId = (function.table.fields.getValue("body") as OfficialStdxChirSemanticValue.Reference).id.toUInt()
        val body = source.values.single { it.id == bodyId }
        assertTrue(body.table.schemaType == "BlockGroup")
        val emptyBody = body.copy(
            table = body.table.copy(
                fields = body.table.fields + ("blocks" to OfficialStdxChirSemanticValue.Sequence(emptyList())),
            ),
        )
        val malformedPackage = source.copyWithValues(
            source.values.map { if (it.id == bodyId) emptyBody else it },
        )

        val error = assertThrows(OfficialStdxChirImportException::class.java) {
            DefaultOfficialStdxChirPackageImporter().importPackage(
                semanticPackage = malformedPackage,
                packageSemanticId = ChirSemanticId("test:official-stdx-empty-function-body"),
            )
        }

        assertTrue(error.message.orEmpty().contains("empty BlockGroup"))
    }

    private fun currentStdxSemanticPackage(): OfficialStdxChirSemanticPackage =
        OfficialStdxChirSemanticPackageDecoder.decode(ChirPackageCodec.serialize(ChirTestFixtures.codecPackage()))

    private fun constantExpressionSemanticPackage(): OfficialStdxChirSemanticPackage {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val literal = ChirConstantValue(ChirSemanticId("const:source"), intType, "1")
        val constantExpressionId = ChirSemanticId("expr:source-constant")
        val constantResult = org.cangnova.cangjie.chir.core.value.ChirLocalValue(
            semanticId = ChirSemanticId("local:source-constant"),
            type = intType,
            name = "constant",
            associatedExpressionId = constantExpressionId,
        )
        val constantExpression = ChirConstantExpression(
            semanticId = constantExpressionId,
            value = literal,
            resultType = intType,
            resultLocalValue = constantResult,
        )
        val binaryId = ChirSemanticId("expr:source-binary")
        val binaryResult = org.cangnova.cangjie.chir.core.value.ChirLocalValue(
            semanticId = ChirSemanticId("local:source-binary"),
            type = intType,
            name = "result",
            associatedExpressionId = binaryId,
        )
        val binary = ChirBinaryExpression(
            semanticId = binaryId,
            operator = "add",
            left = constantResult,
            right = literal,
            resultType = intType,
            resultLocalValue = binaryResult,
        )
        val blockId = ChirSemanticId("block:source-constant")
        val functionId = ChirSemanticId("function:source-constant")
        val function = DefaultChirFunctionDeclaration(
            semanticId = functionId,
            name = "constantConsumer",
            returnType = intType,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = blockId,
                    name = "entry",
                    expressions = listOf(constantExpression, binary),
                    terminator = ChirReturnTerminator(
                        ChirSemanticId("term:source-constant-return"),
                        binaryResult,
                    ),
                ),
            ),
            entryBlockId = blockId,
        )
        val chirPackage = ChirPackage(
            semanticId = ChirSemanticId("package:source-constant"),
            name = "sourceConstant",
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("module:source-constant"),
                    name = "sourceConstant.module",
                    declarations = listOf(function),
                ),
            ),
        )
        return OfficialStdxChirSemanticPackageDecoder.decode(ChirPackageCodec.serialize(chirPackage))
    }

    private fun OfficialStdxChirSemanticPackage.copyWithValues(
        values: List<OfficialStdxChirIndexedTable>,
        metadata: OfficialStdxChirPackageMetadata = this.metadata,
    ): OfficialStdxChirSemanticPackage = OfficialStdxChirSemanticPackage(
        metadata = metadata,
        types = types,
        values = values,
        expressions = expressions,
        definitions = definitions,
    )

    private fun OfficialStdxChirSemanticTable.globalSourceName(): String? {
        val globalValue = (fields["base"] as? OfficialStdxChirSemanticValue.Table)?.value ?: return null
        return (globalValue.fields["srcCodeIdentifier"] as? OfficialStdxChirSemanticValue.Scalar)?.value as? String
    }
}

