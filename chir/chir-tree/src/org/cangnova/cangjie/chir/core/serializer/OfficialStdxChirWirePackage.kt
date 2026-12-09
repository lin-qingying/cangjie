package org.cangnova.cangjie.chir.core.serializer

import CHIRFormat.CHIRPackage
import CHIRFormat.CustomTypeDefElem
import CHIRFormat.ExpressionElem
import CHIRFormat.PackageAccessLevel
import CHIRFormat.Phase
import CHIRFormat.TypeElem
import CHIRFormat.ValueElem
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 官方 Stdx CHIR 表索引域；各域分别使用从 1 开始的 ID 空间。 */
enum class OfficialStdxChirTableDomain {
    TYPE,
    VALUE,
    EXPRESSION,
    DEFINITION,
}

/** 官方 CHIR 四类 union 向量中的一条无损索引引用。 */
data class OfficialStdxChirTableReference(
    val domain: OfficialStdxChirTableDomain,
    val id: UInt,
    val unionTag: UByte,
)

enum class OfficialStdxChirPhase(val wireValue: UByte) {
    RAW(Phase.RAW),
    OPT(Phase.OPT),
    PLUGIN(Phase.PLUGIN),
    ANALYSIS_FOR_CJLINT(Phase.ANALYSIS_FOR_CJLINT),
}

enum class OfficialStdxChirPackageAccessLevel(val wireValue: UByte) {
    INVALID(PackageAccessLevel.INVALID),
    INTERNAL(PackageAccessLevel.INTERNAL),
    PROTECTED(PackageAccessLevel.PROTECTED),
    PUBLIC(PackageAccessLevel.PUBLIC),
}

/** 官方 Stdx CHIR 包根表字段，与仓内 CHIR codec 的字段模型隔离。 */
data class OfficialStdxChirPackageMetadata(
    val name: String?,
    val path: String?,
    val accessLevel: OfficialStdxChirPackageAccessLevel,
    val phase: OfficialStdxChirPhase,
    val packageInitFunctionId: UInt,
    val packageLiteralInitFunctionId: UInt,
)

/**
 * 官方 Stdx CHIR FlatBuffers 包的版本化无损边界。
 *
 * 原始字节是完整载荷的权威表示；[ChirPackageCodec] 也以此 Stdx schema 编解码仓内 CHIR 模型。
 * 表引用保留官方各自独立的 ID 域和 union 判别值，不将索引扁平化或重新编号。
 * 此类型只解析根表元数据与 union 标签，不验证嵌套表图，也不验证跨表 ID；生产消费前必须经过
 * Stdx CHIR 专用的完整结构与语义验证。
 */
class OfficialStdxChirWirePackage internal constructor(
    val metadata: OfficialStdxChirPackageMetadata,
    val typeReferences: List<OfficialStdxChirTableReference>,
    val valueReferences: List<OfficialStdxChirTableReference>,
    val expressionReferences: List<OfficialStdxChirTableReference>,
    val definitionReferences: List<OfficialStdxChirTableReference>,
    private val serializedPackage: ByteArray,
) {
    /** 返回官方 FlatBuffers 载荷的副本。 */
    fun toByteArray(): ByteArray = serializedPackage.copyOf()
}

/**
 * 读取官方 Stdx CHIR wire 格式的根表与 union 索引。
 */
object OfficialStdxChirWirePackageDecoder {
    private const val MINIMUM_FLATBUFFER_SIZE = 8

    /**
 * 解码包根表并保留各类型表索引及完整原始图。该方法不等价于官方 FlatBuffers Verifier，
 * 不可单独作为生产 `.chir` 输入的完整性验证或语义导入入口。
     * 调用方根据编译器版本协议选择 schema；CHIR 文件标识本身不包含 schema 版本。
     */
    fun decode(bytes: ByteArray): OfficialStdxChirWirePackage {
        if (bytes.size < MINIMUM_FLATBUFFER_SIZE) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR payload is shorter than a FlatBuffers root header",
            )
        }

        val stableBytes = bytes.copyOf()
        return try {
            val buffer = ByteBuffer.wrap(stableBytes).order(ByteOrder.LITTLE_ENDIAN)
            validateRootTable(buffer)
            val root = CHIRPackage.getRootAsCHIRPackage(buffer)

            val types = readReferences(
                domain = OfficialStdxChirTableDomain.TYPE,
                tagCount = root.typesTypeLength,
                entryCount = root.typesLength,
                tagAt = root::typesType,
                validTag = { it > TypeElem.NONE && it <= TypeElem.GenericType },
                payloadSize = stableBytes.size,
            )
            val values = readReferences(
                domain = OfficialStdxChirTableDomain.VALUE,
                tagCount = root.valuesTypeLength,
                entryCount = root.valuesLength,
                tagAt = root::valuesType,
                validTag = { it > ValueElem.NONE && it <= ValueElem.BlockGroup },
                payloadSize = stableBytes.size,
            )
            val expressions = readReferences(
                domain = OfficialStdxChirTableDomain.EXPRESSION,
                tagCount = root.exprsTypeLength,
                entryCount = root.exprsLength,
                tagAt = root::exprsType,
                validTag = { it > ExpressionElem.NONE && it <= ExpressionElem.UnaryExpressionBase },
                payloadSize = stableBytes.size,
            )
            val definitions = readReferences(
                domain = OfficialStdxChirTableDomain.DEFINITION,
                tagCount = root.defsTypeLength,
                entryCount = root.defsLength,
                tagAt = root::defsType,
                validTag = { it > CustomTypeDefElem.NONE && it <= CustomTypeDefElem.ExtendDef },
                payloadSize = stableBytes.size,
            )

            val metadata = OfficialStdxChirPackageMetadata(
                name = root.name,
                path = root.path,
                accessLevel = decodeAccessLevel(root.pkgAccessLevel),
                phase = decodePhase(root.phase),
                packageInitFunctionId = root.packageInitFunc,
                packageLiteralInitFunctionId = root.packageLiteralInitFunc,
            )
            OfficialStdxChirWirePackage(
                metadata = metadata,
                typeReferences = types,
                valueReferences = values,
                expressionReferences = expressions,
                definitionReferences = definitions,
                serializedPackage = stableBytes,
            )
        } catch (exception: OfficialStdxChirFormatException) {
            throw exception
        } catch (exception: RuntimeException) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR payload has an invalid root envelope",
                exception,
            )
        }
    }

    private fun readReferences(
        domain: OfficialStdxChirTableDomain,
        tagCount: Int,
        entryCount: Int,
        tagAt: (Int) -> UByte,
        validTag: (UByte) -> Boolean,
        payloadSize: Int,
    ): List<OfficialStdxChirTableReference> {
        if (tagCount < 0 || entryCount < 0 || tagCount > payloadSize || entryCount > payloadSize / Int.SIZE_BYTES) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR $domain vector lengths exceed the payload bounds",
            )
        }
        if (tagCount != entryCount) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR $domain tag count $tagCount does not match entry count $entryCount",
            )
        }

        return List(entryCount) { index ->
            val tag = tagAt(index)
            if (!validTag(tag)) {
                throw OfficialStdxChirFormatException(
                    "Official Stdx CHIR $domain entry ${index + 1} has unsupported union tag $tag",
                )
            }
            OfficialStdxChirTableReference(domain, index.toUInt() + 1u, tag)
        }
    }

    private fun validateRootTable(buffer: ByteBuffer) {
        if (buffer.limit() < MINIMUM_FLATBUFFER_SIZE) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR payload is shorter than a FlatBuffers root header",
            )
        }

        val rootPosition = buffer.getInt(buffer.position()) + buffer.position()
        if (rootPosition < buffer.position() + Int.SIZE_BYTES ||
            rootPosition > buffer.limit() - Int.SIZE_BYTES
        ) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR payload has an out-of-range FlatBuffers root offset",
            )
        }

        val vtablePosition = rootPosition.toLong() - buffer.getInt(rootPosition).toLong()
        if (vtablePosition < 0 || vtablePosition > buffer.limit() - 2L * Short.SIZE_BYTES) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR payload has an out-of-range root vtable offset",
            )
        }

        val vtableStart = vtablePosition.toInt()
        val vtableLength = buffer.getShort(vtableStart).toUShort().toInt()
        val objectLength = buffer.getShort(vtableStart + Short.SIZE_BYTES).toUShort().toInt()
        if (vtableLength < 2 * Short.SIZE_BYTES || objectLength < Int.SIZE_BYTES ||
            vtablePosition + vtableLength > buffer.limit() ||
            rootPosition.toLong() + objectLength > buffer.limit()
        ) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR payload has an invalid root table or vtable length",
            )
        }
    }

    private fun decodePhase(value: UByte): OfficialStdxChirPhase =
        OfficialStdxChirPhase.entries.singleOrNull { it.wireValue == value }
            ?: throw OfficialStdxChirFormatException(
                "Official Stdx CHIR package has unsupported phase $value",
            )

    private fun decodeAccessLevel(value: UByte): OfficialStdxChirPackageAccessLevel =
        OfficialStdxChirPackageAccessLevel.entries.singleOrNull { it.wireValue == value }
            ?: throw OfficialStdxChirFormatException(
                "Official Stdx CHIR package has unsupported access level $value",
            )
}

class OfficialStdxChirFormatException(
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)
