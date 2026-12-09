package org.cangnova.cangjie.chir.core.serializer

import CHIRFormat.CHIRPackage
import org.cangnova.cangjie.chir.core.testkit.OfficialStdxChirFixture
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OfficialStdxChirWirePackageDecoderTest {
    @Test
    fun `current Stdx package preserves all table domains`() {
        val bytes = rawStdxFixture()

        val packageData = OfficialStdxChirWirePackageDecoder.decode(bytes)

        assertEquals("stdx.fixture", packageData.metadata.name)
        assertEquals(OfficialStdxChirPhase.RAW, packageData.metadata.phase)
        assertTrue(packageData.typeReferences.isNotEmpty())
        assertTrue(packageData.valueReferences.isNotEmpty())
        assertTrue(packageData.expressionReferences.isNotEmpty())
        assertTrue(packageData.definitionReferences.isNotEmpty())
        assertArrayEquals(bytes, packageData.toByteArray())
    }

    @Test
    fun `official package metadata and typed table references are preserved`() {
        val bytes = rawStdxFixture()
        val root = CHIRPackage.getRootAsCHIRPackage(ByteBuffer.wrap(bytes))

        val packageData = OfficialStdxChirWirePackageDecoder.decode(bytes)

        assertEquals(root.name, packageData.metadata.name)
        assertEquals(root.path, packageData.metadata.path)
        assertEquals(root.pkgAccessLevel, packageData.metadata.accessLevel.wireValue)
        assertEquals(root.phase, packageData.metadata.phase.wireValue)
        assertEquals(root.packageInitFunc, packageData.metadata.packageInitFunctionId)
        assertEquals(root.packageLiteralInitFunc, packageData.metadata.packageLiteralInitFunctionId)
        assertEquals(OfficialStdxChirPhase.RAW, packageData.metadata.phase)
        assertTrue(!packageData.metadata.name.isNullOrBlank())
        assertTrue(packageData.typeReferences.isNotEmpty())
        assertTrue(packageData.valueReferences.isNotEmpty())
        assertTrue(packageData.expressionReferences.isNotEmpty())
        assertTrue(packageData.definitionReferences.isNotEmpty())
        assertEquals(
            packageData.typeReferences.indices.map { it.toUInt() + 1u },
            packageData.typeReferences.map { it.id },
        )
        assertTrue(packageData.typeReferences.all { it.domain == OfficialStdxChirTableDomain.TYPE })
        assertTrue(packageData.valueReferences.all { it.domain == OfficialStdxChirTableDomain.VALUE })
        assertTrue(packageData.expressionReferences.all { it.domain == OfficialStdxChirTableDomain.EXPRESSION })
        assertTrue(packageData.definitionReferences.all { it.domain == OfficialStdxChirTableDomain.DEFINITION })
        assertEquals(
            (0 until root.typesTypeLength).map(root::typesType),
            packageData.typeReferences.map { it.unionTag },
        )
        assertEquals(
            (0 until root.valuesTypeLength).map(root::valuesType),
            packageData.valueReferences.map { it.unionTag },
        )
        assertEquals(
            (0 until root.exprsTypeLength).map(root::exprsType),
            packageData.expressionReferences.map { it.unionTag },
        )
        assertEquals(
            (0 until root.defsTypeLength).map(root::defsType),
            packageData.definitionReferences.map { it.unionTag },
        )
        assertArrayEquals(bytes, packageData.toByteArray())
    }

    @Test
    fun `decoded package owns its input bytes`() {
        val original = rawStdxFixture()
        val packageData = OfficialStdxChirWirePackageDecoder.decode(original)
        original.fill(0)

        assertTrue(packageData.metadata.name.isNullOrBlank().not())
        assertTrue(packageData.toByteArray().any { it != 0.toByte() })
    }

    @Test
    fun `payload without a valid flatbuffers root table is rejected`() {
        val invalid = ByteArray(16)

        assertThrows(OfficialStdxChirFormatException::class.java) {
            OfficialStdxChirWirePackageDecoder.decode(invalid)
        }
    }

    @Test
    fun `root union vector cannot allocate references beyond the payload`() {
        val invalid = rawStdxFixture()
        overwriteRootVectorLength(invalid, fieldVtableOffset = 12, length = Int.MAX_VALUE)

        assertThrows(OfficialStdxChirFormatException::class.java) {
            OfficialStdxChirWirePackageDecoder.decode(invalid)
        }
    }

    private fun overwriteRootVectorLength(bytes: ByteArray, fieldVtableOffset: Int, length: Int) {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val rootPosition = buffer.getInt(0)
        val vtablePosition = rootPosition - buffer.getInt(rootPosition)
        val fieldOffset = buffer.getShort(vtablePosition + fieldVtableOffset).toInt()
        check(fieldOffset != 0) { "fixture does not contain root vector at vtable offset $fieldVtableOffset" }
        val vectorPointerPosition = rootPosition + fieldOffset
        val vectorPosition = vectorPointerPosition + buffer.getInt(vectorPointerPosition)
        buffer.putInt(vectorPosition, length)
    }

    private fun rawStdxFixture(): ByteArray = ChirPackageCodec.serialize(OfficialStdxChirFixture.packageModel())
}

