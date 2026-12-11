package org.cangnova.cangjie.analysis.api.cfir.signatures

import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor

/** 函数与变量应用签名共享的底层替换器合同，对齐 Kotlin 同名接口。 */
internal interface SubstitutorBasedSignature {
    val coneSubstitutor: ConeSubstitutor
}
