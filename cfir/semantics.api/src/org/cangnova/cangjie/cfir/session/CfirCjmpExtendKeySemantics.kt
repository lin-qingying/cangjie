package org.cangnova.cangjie.cfir.session

import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.dependenciesSymbolProvider
import org.cangnova.cangjie.type.TypeCheckerState
import org.cangnova.cangjie.type.AbstractTypeRefiner
import org.cangnova.cangjie.type.model.TypeConstructorMarker

import org.cangnova.cangjie.cfir.resolve.substitution.substitutorByMap

import org.cangnova.cangjie.cfir.declarations.CfirCjmpExtendKey
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.utils.hasImplicitDefaultUpperBound
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.type.AbstractTypeChecker

/** 无效类型明确没有 merge key；目标、接口和每个泛型参数的约束均保留真实 Cone 类型。 */
fun CfirExtend.cjmpOriginalExtendKey(): CfirCjmpExtendKey? {
    val target = extendedTypeRef.coneTypeOrNull?.takeUnless { it.containsErrorType() } ?: return null
    val interfaces = superTypeRefs.map { it.coneTypeOrNull?.takeUnless { type -> type.containsErrorType() } ?: return null }
    val bounds = typeParameters.map { parameter ->
        val resolved = parameter.bounds.map { it.coneTypeOrNull?.takeUnless { type -> type.containsErrorType() } ?: return null }
        // The parser adds Any to an unconstrained parameter. The CJO can omit that implicit bound.
        if (parameter.hasImplicitDefaultUpperBound) resolved.filterNot { it.classIdOrPrimitiveClassId == StdlibClassIds.Any }
        else resolved
    }
    return CfirCjmpExtendKey(target, typeParameters.map { it.symbol }, interfaces, bounds)
}

/** CJMP 的名义身份比较只在 specific compilation 且确认了精确 common/specific 配对时开放。 */
fun cjmpTypeComparisonContext(session: CfirSession): ConeTypeContext =
    if (session.kind == CfirSession.Kind.Source && session.isCjmpSpecificCompilationEnabled()) {
        CfirCjmpTypeComparisonContext(session, session.typeContext)
    } else {
        session.typeContext
    }

/** 官方 extend 键的类型等价关系；只用于缓存外的准备，不能用打印文本或 ClassId 代替。 */
fun CfirCjmpExtendKey.sameKeyAs(other: CfirCjmpExtendKey, session: CfirSession): Boolean {
    if (typeParameters.size != other.typeParameters.size) return false
    val mapping = other.typeParameters.zip(typeParameters).associate { (common, specific) -> common.cfir to specific.cfir }
    val substitutor = substitutorByMap((mapping).entries.associate { (origin, target) -> origin.symbol to target.symbol.constructType() }, session)
    val comparisonContext = cjmpTypeComparisonContext(session)
    fun equal(first: ConeCangJieType, second: ConeCangJieType): Boolean =
        AbstractTypeChecker.equalTypes(comparisonContext, first, substitutor.substituteOrSelf(second))
    fun sameSet(first: List<ConeCangJieType>, second: List<ConeCangJieType>): Boolean {
        if (first.size != second.size) return false
        val unmatched = second.toMutableList()
        for (type in first) {
            val index = unmatched.indexOfFirst { equal(type, it) }
            if (index < 0) return false
            unmatched.removeAt(index)
        }
        return true
    }
    return equal(target, other.target) && sameSet(interfaces, other.interfaces) &&
            bounds.indices.all { sameSet(bounds[it], other.bounds[it]) }
}

/** CJMP 类型比较仅将已确认的实际化声明对视为同一名义构造器。 */
internal class CfirCjmpTypeComparisonContext(
    override val session: CfirSession,
    private val original: ConeTypeContext,
) : ConeTypeContext by original {
    override fun newTypeCheckerState(
        errorTypesEqualToAnything: Boolean,
        stubTypesEqualToAnything: Boolean,
    ): TypeCheckerState = TypeCheckerState(
        isErrorTypeEqualsToAnything = errorTypesEqualToAnything,
        isStubTypeEqualsToAnything = stubTypesEqualToAnything,
        allowedTypeVariable = false,
        typeSystemContext = this,
        cangjieTypePreparator = ConeTypePreparator(session),
        cangjieTypeRefiner = AbstractTypeRefiner.Default,
    )

    override fun areEqualTypeConstructors(c1: TypeConstructorMarker, c2: TypeConstructorMarker): Boolean {
        if (original.areEqualTypeConstructors(c1, c2)) return true
        val first = c1 as? ConeClassLikeLookupTag ?: return false
        val second = c2 as? ConeClassLikeLookupTag ?: return false
        if (first.classId != second.classId) return false
        val firstSymbol = first.toSymbol(session) ?: return false
        val secondSymbol = second.toSymbol(session) ?: return false
        if (firstSymbol === secondSymbol) return true
        val (specific, common) = if (firstSymbol.cfir.status.isSpecific) {
            firstSymbol.cfir to secondSymbol.cfir
        } else {
            secondSymbol.cfir to firstSymbol.cfir
        }
        if (!specific.status.isSpecific || specific.moduleData !== session.moduleData ||
            !common.status.isCommon || common.moduleData !in session.moduleData.allRefinementDependencies ||
            session.dependenciesSymbolProvider.getClassLikeSymbolsByClassId(common.symbol.classId).none { it === common.symbol }
        ) return false
        val commonIsPhysicalRoot = if (common.origin.fromSource) {
            common.moduleData.session.cfirProvider.getCfirClassifierContainerFileIfAny(common.symbol)
                ?.declarations?.any { it === common } == true
        } else {
            common.cjoDeclarationOrigin?.isTopLevel == true
        }
        if (!commonIsPhysicalRoot) return false
        val specificFile = session.cfirProvider.getCfirClassifierContainerFileIfAny(specific.symbol) ?: return false
        if (specificFile.declarations.none { it === specific }) return false
        val relation = session.cjmpFamilyAggregate.structureFor(specific).classifierRelationFor(common.symbol, session)
        return relation?.specific === specific.symbol
    }
}
