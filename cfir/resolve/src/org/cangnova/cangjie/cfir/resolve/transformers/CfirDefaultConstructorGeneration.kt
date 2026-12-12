package org.cangnova.cangjie.cfir.resolve.transformers

import org.cangnova.cangjie.cfir.containingClassForStaticMemberAttr
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.builder.buildImplicitDefaultConstructor
import org.cangnova.cangjie.cfir.declarations.utils.constructedClassTypeParameterRefs
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagWithFixedSymbol
import org.cangnova.cangjie.cfir.types.ConeSimpleCangJieType
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.SpecialNames
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.fakeElement

/** 原生 AddDefaultCtor 的声明资格；COMMON 与 mirror 不生成新的实例默认构造器。 */
internal fun CfirClassLikeDeclaration.canGenerateDefaultInstanceConstructor(interop: CfirInteropInfo? = interopInfo): Boolean =
    (this is CfirClass || this is CfirStruct) && origin.fromSource && !status.isCommon &&
        interop?.java?.isMirror != true && interop?.objc?.isMirror != true &&
        interop?.objc?.isSyntheticWrapper != true

/**
 * 原始隐式 skeleton 在编译器必需身份完成后按同一资格判据定型。
 * 此操作位于 SUPER_TYPES 工作产品发布前，显式构造器和 static init 不受影响。
 */
internal fun CfirClassLikeDeclaration.prepareDefaultInstanceConstructors(interop: CfirInteropInfo?) {
    if (!origin.fromSource || canGenerateDefaultInstanceConstructor(interop)) return
    val declarations =
        when (this) {
            is org.cangnova.cangjie.cfir.declarations.impl.CfirClassImpl -> declarations
            is org.cangnova.cangjie.cfir.declarations.impl.CfirStructImpl -> declarations
            else -> return
        }
    declarations.removeAll {
        it is CfirConstructor && !it.status.isStatic &&
            it.origin == CfirDeclarationOrigin.Synthetic.ImplicitConstructor
    }
}

/**
 * normal/post 共用真实的 generated init skeleton。独立 Public/FINAL 状态不继承 class 修饰符；
 * 空 Block 是生成阶段的真实实现体，父调用与 CFG 由正常 BODY_RESOLVE 继续完成。
 */
internal fun CfirClassLikeDeclaration.createDefaultInstanceConstructor(interop: CfirInteropInfo? = interopInfo): CfirConstructor {
    require(canGenerateDefaultInstanceConstructor(interop))
    val owner = this
    val generatedSource = source?.fakeElement(CjFakeSourceElementKind.ImplicitConstructor)
    val ownerTag = ConeClassLikeLookupTagWithFixedSymbol(symbol.classId, symbol)
    return buildImplicitDefaultConstructor(
        CfirConstructorSymbol(CallableId(owner.symbol.classId, SpecialNames.INIT)), generatedSource, owner.moduleData,
        false, owner.constructorOwnerType() as ConeSimpleCangJieType,
        constructedClassTypeParameterRefs(owner.typeParameters.map { it.symbol }),
    ).also { it.containingClassForStaticMemberAttr = ownerTag }
}
