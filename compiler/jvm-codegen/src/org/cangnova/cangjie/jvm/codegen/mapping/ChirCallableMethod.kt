package org.cangnova.cangjie.jvm.codegen.mapping

import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration

/** JVM 方法的名称与描述符，由统一签名映射生成。 */
data class JvmMethodSignature(val name: String, val descriptor: String)

/**
 * 对应 Kotlin IrCallableMethod 的调用事实；额外保存 CHIR 首接收者与普通参数的拆分。
 *
 * CHIR 没有 IrDeclaration.parent 指针，owner 由签名映射器在声明图登记时确定。
 */
data class JvmCallableMethod(
    val declaration: ChirFunctionDeclaration,
    val ownerInternalName: String,
    val signature: JvmMethodSignature,
    val isStatic: Boolean,
    val isInterface: Boolean,
    val dispatchReceiverParameter: ChirVariableDeclaration?,
    val parameters: List<ChirVariableDeclaration>,
    val invokeOpcode: Int,
)
