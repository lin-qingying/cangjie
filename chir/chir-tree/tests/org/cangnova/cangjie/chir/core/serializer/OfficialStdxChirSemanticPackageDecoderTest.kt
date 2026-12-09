package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.checker.DefaultChirSourceSemanticGraphValidator
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticDomain
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticGraph
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticNode
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticNodeId
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticTable
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticValue
import org.cangnova.cangjie.chir.core.testkit.OfficialStdxChirFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class OfficialStdxChirSemanticPackageDecoderTest {
    @Test
    fun `imports every official top level domain and nested table`() {
        val bytes = rawStdxFixture()
        val wire = OfficialStdxChirWirePackageDecoder.decode(bytes)

        val imported = OfficialStdxChirSemanticPackageDecoder.decode(bytes)

        assertEquals(wire.metadata, imported.metadata)
        assertTrue(wire.typeReferences.isNotEmpty())
        assertTrue(wire.valueReferences.isNotEmpty())
        assertTrue(wire.expressionReferences.isNotEmpty())
        assertTrue(wire.definitionReferences.isNotEmpty())
        assertEquals(wire.typeReferences.size, imported.types.size)
        assertEquals(wire.valueReferences.size, imported.values.size)
        assertEquals(wire.expressionReferences.size, imported.expressions.size)
        assertEquals(wire.definitionReferences.size, imported.definitions.size)
        assertEquals(
            wire.typeReferences.map { it.id to it.unionTag },
            imported.types.map { it.id to it.unionTag },
        )
        assertEquals(
            wire.valueReferences.map { it.id to it.unionTag },
            imported.values.map { it.id to it.unionTag },
        )
        assertEquals(
            wire.expressionReferences.map { it.id to it.unionTag },
            imported.expressions.map { it.id to it.unionTag },
        )
        assertEquals(
            wire.definitionReferences.map { it.id to it.unionTag },
            imported.definitions.map { it.id to it.unionTag },
        )
        assertEquals(
            imported.types.size + imported.values.size + imported.expressions.size + imported.definitions.size,
            imported.tableCount,
        )
        assertTrue(imported.types.all { it.domain == OfficialStdxChirTableDomain.TYPE })
        assertTrue(imported.values.all { it.domain == OfficialStdxChirTableDomain.VALUE })
        assertTrue(imported.expressions.all { it.domain == OfficialStdxChirTableDomain.EXPRESSION })
        assertTrue(imported.definitions.all { it.domain == OfficialStdxChirTableDomain.DEFINITION })
        assertTrue(imported.types.all { it.table.fields.isNotEmpty() })
        assertTrue(imported.values.all { it.table.fields.isNotEmpty() })
        assertTrue(imported.expressions.all { it.table.fields.isNotEmpty() })
        assertTrue(imported.definitions.all { it.table.fields.isNotEmpty() })
        assertTrue(imported.allTables().size > imported.tableCount)
        assertTrue(imported.allReferences().isNotEmpty())
    }

    @Test
    fun `semantic id map keeps every official id domain independent`() {
        val semanticPackage = OfficialStdxChirSemanticPackageDecoder.decode(
            rawStdxFixture(),
        )
        val ids = OfficialStdxChirSemanticIdMap(
            packageSemanticId = ChirSemanticId("test:official-stdx-package"),
            semanticPackage = semanticPackage,
        )

        assertEquals(semanticPackage.tableCount, ids.allIdentities().values.sumOf { it.size })
        assertEquals(
            4,
            OfficialStdxChirTableDomain.entries
                .map { domain -> ids.idOf(domain, 1u) }
                .toSet()
                .size,
        )
        OfficialStdxChirTableDomain.entries.forEach { domain ->
            assertEquals(
                ids.idOf(domain, 1u),
                ids.idOf(OfficialStdxChirSemanticValue.Reference(domain, 1)),
            )
        }
        assertThrows(OfficialStdxChirFormatException::class.java) {
            ids.idOf(OfficialStdxChirTableDomain.TYPE, 0u)
        }
    }

    @Test
    fun `semantic graph import preserves all domains and validates the complete reference closure`() {
        val semanticPackage = OfficialStdxChirSemanticPackageDecoder.decode(
            rawStdxFixture(),
        )
        val graph = DefaultOfficialStdxChirSemanticGraphImporter().import(
            packageSemanticId = ChirSemanticId("test:official-stdx-package"),
            semanticPackage = semanticPackage,
        )

        assertEquals(semanticPackage.tableCount, graph.nodes.size)
        assertEquals(semanticPackage.types.size, graph.roots.getValue(ChirSourceSemanticDomain.TYPE).size)
        assertEquals(semanticPackage.values.size, graph.roots.getValue(ChirSourceSemanticDomain.VALUE).size)
        assertEquals(semanticPackage.expressions.size, graph.roots.getValue(ChirSourceSemanticDomain.EXPRESSION).size)
        assertEquals(semanticPackage.definitions.size, graph.roots.getValue(ChirSourceSemanticDomain.DEFINITION).size)
        assertTrue(graph.nodes.values.any { it.table.fields.isNotEmpty() })
        assertEquals(graph.nodes.size, graph.nodes.keys.map { it.semanticId }.toSet().size)
        assertTrue(DefaultChirSourceSemanticGraphValidator().validate(graph).issues.isEmpty())
    }

    @Test
    fun `semantic graph validator rejects missing cross domain references`() {
        val packageId = ChirSemanticId("test:invalid-source-graph")
        val typeId = ChirSourceSemanticNodeId(
            ChirSourceSemanticDomain.TYPE,
            ChirSemanticId("test:invalid-source-graph:type:1"),
        )
        val missingValueId = ChirSourceSemanticNodeId(
            ChirSourceSemanticDomain.VALUE,
            ChirSemanticId("test:invalid-source-graph:value:missing"),
        )
        val graph = ChirSourceSemanticGraph(
            packageSemanticId = packageId,
            roots = ChirSourceSemanticDomain.entries.associateWith { domain ->
                if (domain == ChirSourceSemanticDomain.TYPE) listOf(typeId) else emptyList()
            },
            nodes = mapOf(
                typeId to ChirSourceSemanticNode(
                    id = typeId,
                    unionTag = 1.toUByte(),
                    table = ChirSourceSemanticTable(
                        schemaType = "Type",
                        fields = mapOf("target" to ChirSourceSemanticValue.Reference(missingValueId)),
                    ),
                ),
            ),
            metadata = emptyMap(),
        )

        val report = DefaultChirSourceSemanticGraphValidator().validate(graph)

        assertTrue(report.hasErrors)
        assertTrue(report.issues.any { it.message.contains("targets missing VALUE node") })
    }

    @Test
    fun `rejects an invalid nested union table before publishing a package`() {
        val invalid = rawStdxFixture()
        overwriteFirstUnionTableOffset(invalid, fieldVtableOffset = 12)

        assertThrows(OfficialStdxChirFormatException::class.java) {
            OfficialStdxChirSemanticPackageDecoder.decode(invalid)
        }
    }

    @Test
    fun `rejects an out of range package reference`() {
        val invalid = rawStdxFixture()
        overwriteRootUIntField(invalid, fieldVtableOffset = 26, value = -1)

        assertThrows(OfficialStdxChirFormatException::class.java) {
            OfficialStdxChirSemanticPackageDecoder.decode(invalid)
        }
    }

    @Test
    fun `reference domains cover the official schema id comments`() {
        val schemaText = Files.readString(
            repositoryRoot().toPath().resolve("flatbuffers-gen/flatbuffers/StdxChirFormat.fbs"),
        )
        val documented = documentedReferenceFields(schemaText)
        val semantics = OfficialStdxChirReferenceSemantics.documentedFields()

        assertTrue(semantics.keys.containsAll(documented.keys), "missing schema ID semantics: ${documented.keys - semantics.keys}")
        documented.forEach { (field, domain) ->
            assertEquals(domain, semantics[field], "${field.first}.${field.second}")
        }
        assertEquals(
            OfficialStdxChirTableDomain.VALUE,
            OfficialStdxChirReferenceSemantics.referenceDomain("MemberVarInfo", "initializerFunc"),
        )
        assertEquals(
            OfficialStdxChirTableDomain.VALUE,
            OfficialStdxChirReferenceSemantics.referenceDomain("CustomTypeDef", "instanceVarInitFunc"),
        )
    }

    private fun OfficialStdxChirSemanticPackage.allTables(): List<OfficialStdxChirSemanticTable> =
        (types + values + expressions + definitions).flatMap { indexed ->
            buildList { addTableAndNested(indexed.table) }
        }

    private fun OfficialStdxChirSemanticPackage.allReferences(): List<OfficialStdxChirSemanticValue.Reference> =
        allTables().flatMap { table ->
            table.fields.values.flatMap { value ->
                buildList {
                    fun collect(nested: OfficialStdxChirSemanticValue) {
                        when (nested) {
                            is OfficialStdxChirSemanticValue.Reference -> add(nested)
                            is OfficialStdxChirSemanticValue.Sequence -> nested.values.forEach(::collect)
                            else -> Unit
                        }
                    }
                    collect(value)
                }
            }
        }

    private fun documentedReferenceFields(schemaText: String): Map<Pair<String, String>, OfficialStdxChirTableDomain> {
        var tableName: String? = null
        val fields = linkedMapOf<Pair<String, String>, OfficialStdxChirTableDomain>()
        val tablePattern = Regex("^table\\s+([A-Za-z0-9_]+)")
        val fieldPattern = Regex("^\\s*([A-Za-z0-9_]+)\\s*:")
        val targetPattern = Regex("\\b(?:use|used)\\s+(types|values|exprs|defs|type|value|def)s?\\b", RegexOption.IGNORE_CASE)
        val identityPattern = Regex("\\bcurrent\\s+id\\s+in\\s+(types|values|exprs|defs)\\b", RegexOption.IGNORE_CASE)
        schemaText.lineSequence().forEach { line ->
            tablePattern.find(line)?.let { tableName = it.groupValues[1] }
            val field = fieldPattern.find(line)?.groupValues?.get(1) ?: return@forEach
            val table = tableName ?: return@forEach
            val comment = line.substringAfter("//", "")
            val domainName = identityPattern.find(comment)?.groupValues?.get(1)
                ?: targetPattern.find(comment)?.groupValues?.get(1)
                ?: if (comment.contains("use valueID", ignoreCase = true)) "values" else null
                ?: return@forEach
            val domain = when (domainName.lowercase()) {
                "types", "type" -> OfficialStdxChirTableDomain.TYPE
                "values", "value" -> OfficialStdxChirTableDomain.VALUE
                "exprs" -> OfficialStdxChirTableDomain.EXPRESSION
                "defs", "def" -> OfficialStdxChirTableDomain.DEFINITION
                else -> error("unsupported reference domain $domainName")
            }
            fields[table to field] = domain
        }
        return fields
    }

    private fun overwriteRootUIntField(bytes: ByteArray, fieldVtableOffset: Int, value: Int) {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val rootPosition = buffer.getInt(0)
        val vtablePosition = rootPosition - buffer.getInt(rootPosition)
        val fieldOffset = buffer.getShort(vtablePosition + fieldVtableOffset).toInt() and 0xFFFF
        check(fieldOffset != 0) { "fixture has no root uint32 at vtable offset $fieldVtableOffset" }
        buffer.putInt(rootPosition + fieldOffset, value)
    }

    private fun MutableList<OfficialStdxChirSemanticTable>.addTableAndNested(
        table: OfficialStdxChirSemanticTable,
    ) {
        add(table)
        table.fields.values.forEach { value ->
            when (value) {
                is OfficialStdxChirSemanticValue.Table -> addTableAndNested(value.value)
                is OfficialStdxChirSemanticValue.Union -> addTableAndNested(value.value)
                is OfficialStdxChirSemanticValue.Sequence -> value.values.forEach { nested ->
                    when (nested) {
                        is OfficialStdxChirSemanticValue.Table -> addTableAndNested(nested.value)
                        is OfficialStdxChirSemanticValue.Union -> addTableAndNested(nested.value)
                        else -> Unit
                    }
                }
                is OfficialStdxChirSemanticValue.Bytes,
                OfficialStdxChirSemanticValue.NullValue,
                is OfficialStdxChirSemanticValue.Reference,
                is OfficialStdxChirSemanticValue.Scalar,
                -> Unit
            }
        }
    }

    private fun overwriteFirstUnionTableOffset(bytes: ByteArray, fieldVtableOffset: Int) {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val rootPosition = buffer.getInt(0)
        val vtablePosition = rootPosition - buffer.getInt(rootPosition)
        val fieldOffset = buffer.getShort(vtablePosition + fieldVtableOffset).toInt() and 0xFFFF
        check(fieldOffset != 0) { "fixture has no union table vector at vtable offset $fieldVtableOffset" }
        val vectorPointerPosition = rootPosition + fieldOffset
        val vectorPosition = vectorPointerPosition + buffer.getInt(vectorPointerPosition)
        check(buffer.getInt(vectorPosition) > 0) { "fixture union vector is empty" }
        buffer.putInt(vectorPosition + Int.SIZE_BYTES, Int.MAX_VALUE)
    }

    private fun rawStdxFixture(): ByteArray = ChirPackageCodec.serialize(OfficialStdxChirFixture.packageModel())

    private fun repositoryRoot(): File {
        var directory = File(System.getProperty("user.dir")).absoluteFile
        while (true) {
            if (File(directory, "settings.gradle.kts").isFile) return directory
            directory = directory.parentFile ?: error("repository root not found")
        }
    }
}

