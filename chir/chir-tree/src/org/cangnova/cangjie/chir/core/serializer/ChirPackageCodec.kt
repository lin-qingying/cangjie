package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirPackage

/** CHIR 包的 Stdx CHIR FlatBuffers 编解码入口。 */
object ChirPackageCodec {
    /** 将仓内 CHIR 模型编码为官方当前 Stdx CHIR schema。 */
    fun serialize(chirPackage: ChirPackage): ByteArray = OfficialStdxChirPackageEncoder.serialize(chirPackage)

    /** 使用当前 Stdx schema 解码并导入仓内 CHIR 模型。 */
    fun deserialize(bytes: ByteArray): ChirPackage {
        try {
            val semanticPackage = OfficialStdxChirSemanticPackageDecoder.decode(bytes)
            val pathMetadata = OfficialStdxChirPackageEncoder.decodeCodecPath(semanticPackage.metadata.path)
            val packageIdentity = pathMetadata?.packageSemanticId
                ?: semanticPackage.metadata.path?.takeIf(String::isNotBlank)?.let(::ChirSemanticId)
                ?: throw ChirSerializationException("Official Stdx CHIR package path is missing")
            return DefaultOfficialStdxChirPackageImporter().importPackageWithCodecMetadata(
                semanticPackage = semanticPackage,
                packageSemanticId = packageIdentity,
                expressionSemanticIds = pathMetadata?.expressionSemanticIds.orEmpty(),
                definitionSemanticIds = pathMetadata?.definitionSemanticIds.orEmpty(),
                functionModules = pathMetadata?.functionModules.orEmpty(),
                blockNames = pathMetadata?.blockNames.orEmpty(),
            )
        } catch (exception: ChirSerializationException) {
            throw exception
        } catch (exception: RuntimeException) {
            throw ChirSerializationException(
                "Could not import Stdx CHIR package: ${exception.message ?: exception.javaClass.simpleName}",
                exception,
            )
        }
    }
}
