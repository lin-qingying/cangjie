package org.cangnova.cangjie.llvm.api.plan

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class PlanMetadataTest {
    private fun plan(): LlvmModulePlan {
        val type = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val table = PlanMetadataTableBuilder()
        val text = table.string("反射\u0000名称")
        val value = table.constant(0)
        val empty = table.tuple(emptyList())
        val shared = table.tuple(listOf(text, value, null, empty))
        val distinct = table.tuple(listOf(shared), distinct = true)
        return LlvmModulePlan(
            moduleName = "metadata",
            targetTriple = "",
            dataLayout = "",
            types = listOf(type),
            functions =
                listOf(
                    PlanFunction(
                        "decl",
                        type.id,
                        emptyList(),
                        emptyList(),
                        metadata = listOf(PlanMetadataAttachment("ReflectionFunc", shared)),
                    ),
                ),
            globals =
                listOf(
                    PlanGlobal(
                        "flags",
                        type.id,
                        true,
                        null,
                        initializerConstantIndex = 0,
                        metadata = listOf(PlanMetadataAttachment("custom", shared), PlanMetadataAttachment("custom", distinct)),
                    ),
                ),
            constants = listOf(PlanConstant(type.id, PlanConstantKind.BITS, 7)),
            metadata = table.build(),
            namedMetadata = listOf(PlanNamedMetadata("types", listOf(shared, shared, distinct)), PlanNamedMetadata("empty", emptyList())),
        )
    }

    @Test
    fun `typed metadata preserves shared null distinct function and named nodes`() {
        val plan = plan()
        val bytes = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(bytes))
        assertArrayEquals(bytes, LlvmModulePlanCodec.encode(LlvmModulePlanCodec.decode(bytes)))
    }

    @Test
    fun `metadata tables reject cycles forward operands and invalid attachment roots`() {
        val plan = plan()
        val badTables =
            listOf(
                listOf(PlanMetadata.Tuple(listOf(PlanMetadataId(0)))),
                listOf(PlanMetadata.Tuple(listOf(PlanMetadataId(1))), PlanMetadata.StringValue("next")),
                listOf(PlanMetadata.Tuple(listOf(PlanMetadataId(-1)))),
                listOf(PlanMetadata.ConstantValue(-1)),
                listOf(PlanMetadata.ConstantValue(99)),
            )
        for (table in badTables) {
            assertThrows(IllegalArgumentException::class.java) { plan.copy(metadata = table).validate() }
        }
        for (id in listOf(PlanMetadataId(-1), PlanMetadataId(0), PlanMetadataId(1), PlanMetadataId(99))) {
            assertThrows(IllegalArgumentException::class.java) {
                plan.copy(globals = listOf(plan.globals.single().copy(metadata = listOf(PlanMetadataAttachment("custom", id))))).validate()
            }
            assertThrows(IllegalArgumentException::class.java) {
                plan.copy(namedMetadata = listOf(PlanNamedMetadata("types", listOf(id)))).validate()
            }
        }
        assertThrows(IllegalArgumentException::class.java) { plan.copy(namedMetadata = plan.namedMetadata + plan.namedMetadata).validate() }
        assertThrows(IllegalArgumentException::class.java) {
            plan
                .copy(
                    functions =
                        listOf(
                            plan.functions.single().copy(metadata = listOf(PlanMetadataAttachment("bad\u0000", PlanMetadataId(2)))),
                        ),
                ).validate()
        }
    }

    @Test
    fun `metadata builder interns ordinary values but retains distinct identity and snapshots`() {
        val table = PlanMetadataTableBuilder()
        val text = table.string("same")
        assertEquals(text, table.string("same"))
        assertEquals(table.constant(3), table.constant(3))
        val operands = mutableListOf<PlanMetadataId?>(text)
        val tuple = table.tuple(operands)
        val snapshot = table.build()
        operands[0] = null
        assertEquals(tuple, table.tuple(listOf(text)))
        assertEquals(listOf(text), (snapshot[tuple.value] as PlanMetadata.Tuple).operands)
        assertNotEquals(table.tuple(listOf(text), true), table.tuple(listOf(text), true))
        assertEquals(3, snapshot.size)
        assertThrows(IllegalArgumentException::class.java) { table.tuple(listOf(PlanMetadataId(99))) }
        assertThrows(IllegalArgumentException::class.java) { table.constant(-1) }
    }
}
