package org.cangnova.cangjie.cfir.resolve.providers.macro

import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.CfirSessionComponent
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement

/** 宏语义可用性由真实构造操作产生，不能由 snapshot == null 猜测编译状态。 */
enum class CfirMacroSemanticState { PENDING, NEEDS_BUILD, FAILED, READY, NOT_REQUIRED }

/** 当前未完成的真实替换域；包声明与成员声明分别影响其实际命名空间，不推测生成名称。 */
data class CfirMacroSemanticDependency(
    val state: CfirMacroSemanticState,
    val packageFqName: FqName,
    val ownerClassId: ClassId?,
    val source: CjSourceElement?,
    val macroName: String,
    val reason: String,
    /** 局部声明、表达式、参数和 extend 槽位不会扩张为整个包或名义类名称空间。 */
    val affectsNamespace: Boolean,
    val organizationName: Name?,
)

/** 当前输入的可用产品；token 改变时，不完整诊断不能作为最终结果永久缓存。 */
class CfirMacroSemanticAvailabilitySnapshot(
    val token: Long,
    val state: CfirMacroSemanticState,
    dependencies: List<CfirMacroSemanticDependency>,
) {
    val dependencies: List<CfirMacroSemanticDependency> = java.util.Collections.unmodifiableList(dependencies.toList())
    val isComplete: Boolean get() = state == CfirMacroSemanticState.READY || state == CfirMacroSemanticState.NOT_REQUIRED
}

/** 构造服务实现，解析/checker 只消费 CFIR 合同，不依赖引擎、Analysis 或宿主类型。 */
interface CfirMacroSemanticAvailability : CfirSessionComponent {
    fun current(): CfirMacroSemanticAvailabilitySnapshot
}

val CfirSession.macroSemanticAvailabilityOrNull: CfirMacroSemanticAvailability? by CfirSession.nullableSessionComponentAccessor()

/** 空查找携带明确的不完整依赖原因；这不是未声明结论，也不包装成隐藏诊断。 */
class ConeMacroSemanticIncompleteDiagnostic(
    val dependency: CfirMacroSemanticDependency,
) : ConeDiagnostic {
    override val reason: String get() = "${dependency.state}: ${dependency.macroName}: ${dependency.reason}"
}

fun CfirSession.macroNamespaceIncompleteDiagnostics(
    packageFqName: FqName,
    ownerClassId: ClassId? = null,
    organizationName: Name? = null,
): List<ConeDiagnostic> =
    macroSemanticAvailabilityOrNull
        ?.current()
        ?.dependencies
        .orEmpty()
        .filter {
            it.affectsNamespace && it.packageFqName == packageFqName && it.ownerClassId == ownerClassId &&
                (organizationName == null || it.organizationName == organizationName)
        }.map(::ConeMacroSemanticIncompleteDiagnostic)
