package org.cangnova.cangjie.jvm.codegen.mapping

import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirCustomTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirInterfaceDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.effectiveMemberDeclarations
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.jvm.codegen.context.JvmAbiAttributes
import org.cangnova.cangjie.jvm.codegen.context.JvmBackendContext
import org.cangnova.cangjie.jvm.codegen.diagnostics.JvmCodegenException
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * 对齐 Kotlin MethodSignatureMapper：声明、调用和函数句柄共享同一方法身份与 JVM 签名。
 *
 * CHIR 的实例接收者是首个 ABI 形参，JVM 将其绑定到 slot 0，不写入方法 descriptor。
 * owner 来自真实声明树，不能由函数名或函数类型中的历史 receiver 字段推测。
 */
class MethodSignatureMapper(private val context: JvmBackendContext) {
    private val methods = linkedMapOf<ChirSemanticId, JvmCallableMethod>()

    /** 在生成任何函数体前登记全部声明，支持跨模块、跨类型和前向调用。 */
    fun registerDeclarations(modules: List<ChirModule>) {
        modules.forEach { module ->
            registerDeclarations(
                module.declarations,
                context.namePolicy.moduleInternalName(context.inputPackage, module),
                isTypeMember = false,
                isInterface = false,
                isExtend = false,
            )
        }
    }

    /** 获取声明的唯一 JVM 方法布局。 */
    fun mapFunction(function: ChirFunctionDeclaration): JvmCallableMethod =
        methods[function.semanticId]
            ?: throw JvmCodegenException("unregistered JVM function '${function.name}'", function.semanticId)

    /** JVM 描述符只包含普通参数；接收者由方法布局单独保存。 */
    fun mapSignature(function: ChirFunctionDeclaration): JvmMethodSignature = mapFunction(function).signature

    /** 依据实际 callee 声明选择 static、virtual、interface 或 super 调用。 */
    fun mapToCallableMethod(value: ChirFunctionValue, isSuperCall: Boolean = false): JvmCallableMethod {
        val target = methods[value.semanticId]
            ?: throw JvmCodegenException("unresolved local JVM function '${value.name}'", value.semanticId)
        if (isSuperCall && target.isStatic) {
            throw JvmCodegenException("a JVM super call cannot target a static function", value.semanticId)
        }
        return if (isSuperCall) target.copy(invokeOpcode = Opcodes.INVOKESPECIAL) else target
    }

    private fun registerDeclarations(
        declarations: List<ChirDeclaration>,
        ownerInternalName: String,
        isTypeMember: Boolean,
        isInterface: Boolean,
        isExtend: Boolean,
    ) {
        declarations.forEach { declaration ->
            when (declaration) {
                is ChirFunctionDeclaration -> registerFunction(
                    declaration,
                    ownerInternalName,
                    isStatic = !isTypeMember || isExtend || declaration.isStatic,
                    isInterface = isInterface,
                )
                is ChirCustomTypeDeclaration -> registerDeclarations(
                    declaration.effectiveMemberDeclarations(),
                    context.namePolicy.typeInternalName(context.inputPackage, declaration),
                    isTypeMember = true,
                    isInterface = declaration is ChirInterfaceDeclaration ||
                        (declaration is ChirClassDeclaration && declaration.isInterface),
                    isExtend = declaration is ChirExtendDeclaration,
                )
                is ChirTypeDeclaration, is ChirVariableDeclaration -> Unit
            }
        }
    }

    private fun registerFunction(
        function: ChirFunctionDeclaration,
        ownerInternalName: String,
        isStatic: Boolean,
        isInterface: Boolean,
    ) {
        if (isStatic && function.isAbstract) {
            throw JvmCodegenException(
                "Cangjie static abstract methods require lowering before JVM method generation",
                function.semanticId,
            )
        }
        val isConstructor = JvmAbiAttributes.optionalString(function.attributes, JvmAbiAttributes.INVOKE_KIND) == "constructor" ||
            function.name == "<init>" || JvmAbiAttributes.optionalString(function.attributes, JvmAbiAttributes.NAME) == "<init>"
        val receiver = if (isStatic) null else function.parameters.firstOrNull()
            ?: throw JvmCodegenException("JVM instance function '${function.name}' has no ABI receiver parameter", function.semanticId)
        if (receiver != null && context.typeMapper.mapValueType(receiver.type) != Type.getObjectType(ownerInternalName)) {
            throw JvmCodegenException(
                "JVM instance function '${function.name}' receiver does not match declaring owner '$ownerInternalName'",
                receiver.semanticId,
            )
        }
        val parameters = if (isStatic) function.parameters else function.parameters.drop(1)
        val name = JvmAbiAttributes.optionalString(function.attributes, JvmAbiAttributes.NAME)
            ?: if (isConstructor) "<init>" else context.namePolicy.functionJvmName(function)
        val descriptor = JvmAbiAttributes.optionalString(function.attributes, JvmAbiAttributes.DESCRIPTOR)
            ?: Type.getMethodDescriptor(
                if (isConstructor) Type.VOID_TYPE else context.typeMapper.mapReturnType(function.returnType),
                *parameters.map { context.typeMapper.mapValueType(it.type) }.toTypedArray(),
            )
        val method = JvmCallableMethod(
            declaration = function,
            ownerInternalName = ownerInternalName,
            signature = JvmMethodSignature(name, descriptor),
            isStatic = isStatic,
            isInterface = isInterface,
            dispatchReceiverParameter = receiver,
            parameters = parameters,
            invokeOpcode = when {
                isConstructor -> Opcodes.INVOKESPECIAL
                isStatic -> Opcodes.INVOKESTATIC
                isInterface -> Opcodes.INVOKEINTERFACE
                else -> Opcodes.INVOKEVIRTUAL
            },
        )
        if (methods.putIfAbsent(function.semanticId, method) != null) {
            throw JvmCodegenException("duplicate JVM function declaration identity", function.semanticId)
        }
    }
}
