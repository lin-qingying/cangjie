package org.cangnova.cangjie.chir.core.serializer

/** CHIR 序列化或反序列化失败异常。 */
class ChirSerializationException(
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)
