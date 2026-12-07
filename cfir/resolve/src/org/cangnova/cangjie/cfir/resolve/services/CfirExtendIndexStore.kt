package org.cangnova.cangjie.cfir.resolve.services

import com.intellij.openapi.progress.ProcessCanceledException

import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirClassKind
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirPrimitiveTypeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRefsOwner
import org.cangnova.cangjie.cfir.declarations.callableNameOrNull
import org.cangnova.cangjie.cfir.resolve.CfirTypeResolver
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.CfirSessionComponent
import org.cangnova.cangjie.cfir.session.services.CfirExtendInheritedInterfaceSemantic
import org.cangnova.cangjie.cfir.session.services.CfirExtendInterfaceOccurrence
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeProjection
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.types.abbreviatedType
import org.cangnova.cangjie.cfir.types.arrayElementType
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.declaredExtendTargetKey
import org.cangnova.cangjie.cfir.types.expandedExtendTargetKey
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.generateGenericTypeMapping
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.type.model.TypeConstructorMarker

/**
 * CFIR extend 语义索引仓库。
 *
 * 该服务把文件中的 `CfirExtend` 声明归一化为稳定的语义模型，并缓存目标类型、包、
 * 来源、接口闭包、默认成员和成员 owner 等索引，供 checker、scope、可见性和规则查询服务共享。
 */
class CfirExtendIndexStore(
    /** 生产 session，用于完整 typealias 递归规范化；纯索引单元测试可不提供。 */
    private val session: CfirSession? = null,
) : CfirSessionComponent {
    /** extend 索引版本号；每次 rebuild 完成后递增，供依赖方失效本地缓存。 */
    @Volatile
    var modificationCount: Long = 0
        private set

    /** 最近一次 rebuild 中逐条建模失败的声明数量。 */
    @Volatile
    var lastRebuildFailureCount: Int = 0
        private set

    /** 最近一次 rebuild 中首个建模失败的异常，供调用方记录日志。 */
    @Volatile
    var lastRebuildFailure: Exception? = null
        private set

    /** 当前 session 内所有 extend 语义模型，按稳定比较器排序。 */
    private var models: List<CfirExtendSemanticModel> = emptyList()
    /** 按被扩展目标键分组的 extend 模型。 */
    private var modelsByTargetKey: Map<CfirExtendTargetKey, List<CfirExtendSemanticModel>> = emptyMap()
    /** 按完整实例化目标模式分组的 extend 模型。 */
    private var modelsByTargetSemanticKey: Map<String, List<CfirExtendSemanticModel>> = emptyMap()
    /** extend 声明及 supertype 下标到重复接口 occurrence 判定结果的索引。 */
    private var duplicateInterfaceOccurrenceByDeclaration: Map<CfirExtend, Map<Int, CfirExtendInterfaceOccurrence>> = emptyMap()
    /** 按声明所在包分组的 extend 模型。 */
    private var modelsByPackage: Map<FqName, List<CfirExtendSemanticModel>> = emptyMap()
    /** 按语义来源分组的 extend 模型。 */
    private var modelsByOrigin: Map<CfirExtendSemanticOrigin, List<CfirExtendSemanticModel>> = emptyMap()
    /** extend 声明节点到其语义模型的索引。 */
    private var modelByDeclaration: Map<CfirExtend, CfirExtendSemanticModel> = emptyMap()
    /** 声明节点与其稳定源码锚点对应的结构性文件索引，在类型与继承语义完成前即可使用。 */
    private data class DeclarationSourceIndex(
        val fileByDeclaration: Map<CfirExtend, CfirFile>,
        val fileBySource: Map<CjSourceElement, CfirFile>,
    )

    @Volatile
    private var declarationSourceIndex = DeclarationSourceIndex(emptyMap(), emptyMap())
    /** extend 成员符号到 owner extend 声明的结构索引，不依赖 extend 语义模型。 */
    @Volatile
    private var containingExtendByCallableSymbol: Map<CfirCallableSymbol<*>, CfirExtend> = emptyMap()
    /** 最近一次重建索引使用的类型解析器，查询接口成员的最终签名时继续复用。 */
    private lateinit var typeResolver: CfirTypeResolver
    /** 接口 ClassId 到“自身 + 传递父接口”闭包的缓存。 */
    private var interfaceClosureByClassId: Map<ClassId, Set<ClassId>> = emptyMap()

    /**
     * 在 extend 头部类型懒解析前记录声明所属文件。
     *
     * 该索引只保存 CFIR 文件已确定的 owner 与 package，不依赖尚未完成的目标类型、supertype 或接口闭包。
     */
    @Synchronized
    fun recordDeclarationSources(files: List<CfirFile>) {
        val fileByDeclaration = buildMap<CfirExtend, CfirFile> {
            for (file in files) {
                for (declaration in file.declarations) {
                    if (declaration is CfirExtend) put(declaration, file)
                }
            }
        }
        val callableOwners = buildMap {
            for (file in files) {
                for (declaration in file.declarations) {
                    val extend = declaration as? CfirExtend ?: continue
                    for (member in extend.declarations) {
                        val callable = member as? CfirCallableDeclaration ?: continue
                        put(callable.symbol, extend)
                    }
                }
            }
        }
        containingExtendByCallableSymbol = callableOwners
        val fileBySource = buildMap<CjSourceElement, CfirFile> {
            for (file in files) {
                for (declaration in file.declarations) {
                    if (declaration is CfirExtend) {
                        declaration.source?.let { put(it, file) }
                    }
                }
            }
        }
        declarationSourceIndex = DeclarationSourceIndex(fileByDeclaration, fileBySource)
    }

    /** 返回 extend 声明对应的源码文件。 */
    fun containingFileOf(declaration: Any): CfirFile? {
        val extend = declaration as? CfirExtend ?: return modelForDeclaration(declaration)?.containingFile
        val sourceIndex = declarationSourceIndex
        return sourceIndex.fileByDeclaration[extend]
            ?: extend.source?.let(sourceIndex.fileBySource::get)
            ?: modelByDeclaration[extend]?.containingFile
    }

    /** 返回 extend 声明的 package；类型解析期间也可由结构性文件 owner 得到。 */
    fun packageFqNameOf(declaration: Any): FqName? {
        val extend = declaration as? CfirExtend ?: return modelForDeclaration(declaration)?.packageFqName
        val sourceIndex = declarationSourceIndex
        return (sourceIndex.fileByDeclaration[extend]
            ?: extend.source?.let(sourceIndex.fileBySource::get))?.packageDirective?.packageFqName
            ?: modelByDeclaration[extend]?.packageFqName
    }

    /**
     * 基于当前文件集合重建所有 extend 语义索引。
     *
     * 该方法是同步入口，保证模型列表与各类派生索引在同一批文件快照下更新。
     *
     * 失败粒度是**单条 extend 声明**：官方 `UpdateExtendMap` 对一条坏 extend 只 `continue`
     * （`external/cangjie_compiler/src/Sema/TypeCheckExtend.cpp:358-407`），其余声明照常入表；
     * 这里同样跳过失败的声明而不是让整批重建失败——整批失败会让调用方在每次查询时重试并再次抛错。
     * 失败信息由 [lastRebuildFailureCount] / [lastRebuildFailure] 暴露给 provider 记录日志，
     * 存储层本身不依赖日志设施。
     */
    @Synchronized
    fun rebuild(files: List<CfirFile>, resolver: CfirTypeResolver) {
        recordDeclarationSources(files)
        typeResolver = resolver
        val collected = buildList {
            var failures = 0
            var firstFailure: Exception? = null
            for (file in files) {
                for ((declarationIndex, declaration) in file.declarations.withIndex()) {
                    if (declaration !is CfirExtend) continue
                    val model = try {
                        declaration.toSemanticModel(file, declarationIndex, resolver)
                    } catch (cancelled: ProcessCanceledException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        failures++
                        if (firstFailure == null) firstFailure = failure
                        null
                    }
                    if (model != null) add(model)
                }
            }
            lastRebuildFailureCount = failures
            lastRebuildFailure = firstFailure
        }
        val next = collected.sortedWith(semanticModelComparator)

        models = next
        modelByDeclaration = next.associateBy { it.declaration }
        modelsByTargetKey = next.filter { it.targetKey != null }.groupBy { it.targetKey!! }
        modelsByTargetSemanticKey = next.filter { it.targetSemanticKey != null }.groupBy { it.targetSemanticKey!! }
        duplicateInterfaceOccurrenceByDeclaration = buildDuplicateInterfaceOccurrences(next)
        modelsByPackage = next.groupBy { it.packageFqName }
        modelsByOrigin = next.groupBy { it.origin }
        interfaceClosureByClassId = buildInterfaceClosureMap(next, resolver)
        modificationCount++
    }

    /**
     * 返回当前已索引的全部 extend 语义模型。
     */
    fun allModels(): List<CfirExtendSemanticModel> = models

    /**
     * 按原始 extend 声明查询语义模型。
     */
    fun modelForDeclaration(declaration: Any): CfirExtendSemanticModel? = modelByDeclaration[declaration]

    /**
     * 目标身份来自已解析声明头部，与声明是否拥有源码文件无关。
     * 库扩展不进入源码 occurrence 索引，但必须参与相同的继承关系查询。
     */
    fun targetKeyOf(declaration: Any): CfirExtendTargetKey? =
        (declaration as? CfirExtend)?.extendedTypeRef?.coneTypeOrNull?.expandedExtendTargetKey

    /** 源码和库声明共用已解析接口引用的有效性判定。 */
    fun inheritedInterfaceClassIdsOf(declaration: Any): List<ClassId> =
        (declaration as? CfirExtend)?.superTypeRefs
            ?.mapNotNull { it.toDirectInterfaceClassIdOrNull(typeResolver) }
            .orEmpty()

    /**
     * 查询指定目标键上的所有 extend 模型。
     */
    fun modelsForTarget(targetKey: CfirExtendTargetKey): List<CfirExtendSemanticModel> =
        modelsByTargetKey[targetKey].orEmpty()

    /**
     * 查询完整实例化目标模式相同的所有 extend 模型。
     */
    fun modelsForSemanticTarget(targetSemanticKey: String): List<CfirExtendSemanticModel> =
        modelsByTargetSemanticKey[targetSemanticKey].orEmpty()

    /**
     * 查询指定直接接口的重复检查 occurrence 信息。
     *
     * 分组数量和最终 owner 已在 rebuild 阶段按稳定源码顺序确定，避免 checker 对
     * declaration 级 `.last()` 做二次推断并把同一声明中的多个引用错误地同时标记。
     */
    fun duplicateInterfaceOccurrenceOf(
        declaration: Any,
        superTypeIndex: Int,
    ): CfirExtendInterfaceOccurrence? =
        (declaration as? CfirExtend)
            ?.let(duplicateInterfaceOccurrenceByDeclaration::get)
            ?.get(superTypeIndex)

    /**
     * 查询指定 class-like 目标上的所有 extend 模型。
     */
    fun modelsForClass(classId: ClassId): List<CfirExtendSemanticModel> =
        modelsForTarget(CfirExtendTargetKey.ClassLike(classId))

    /**
     * 查询指定包内声明的所有 extend 模型。
     */
    fun modelsInPackage(packageFqName: FqName): List<CfirExtendSemanticModel> = modelsByPackage[packageFqName].orEmpty()

    /**
     * 查询指定语义来源的所有 extend 模型。
     */
    fun modelsByOrigin(origin: CfirExtendSemanticOrigin): List<CfirExtendSemanticModel> = modelsByOrigin[origin].orEmpty()

    /**
     * 查询某个 callable 符号所属的 extend 声明。
     */
    fun containingExtendOf(symbol: CfirCallableSymbol<*>): CfirExtend? = containingExtendByCallableSymbol[symbol]

    /**
     * 返回接口中默认实现且最终 callable 签名不依赖接口类型参数的成员名。
     *
     * extend 索引在 EXTENSIONS 阶段建立，此时隐式函数返回类型尚未完成 body inference。
     * 因此该项不能缓存早期 type ref，必须在 checker 查询时读取同一声明的最终返回类型。
     */
    fun defaultIndependentMembersOfInterface(interfaceClassId: ClassId): List<Name> {
        check(::typeResolver.isInitialized) { "Extend index must be rebuilt before querying interface members" }
        return buildDefaultIndependentMembersForInterface(interfaceClassId, typeResolver)
    }

    /**
     * 返回单条 extend 声明直接接口及其传递父接口组成的稳定闭包。
     *
     * orphan rule 必须与索引层缓存的闭包语义保持一致，不能在 checker 里重新递归 provider，
     * 否则会出现 duplicate/orphan 两套规则对同一声明看到不同接口集合的问题。
     */
    fun inheritedInterfaceClosureClassIdsOf(declaration: Any): Set<ClassId> {
        return buildLinkedSet {
            for (interfaceClassId in inheritedInterfaceClassIdsOf(declaration)) {
                addAll(interfaceClosureClassIds(interfaceClassId))
            }
        }
    }

    /** 按需将库接口加入同一闭包缓存，不构造虚假的源码文件或另一套继承图。 */
    @Synchronized
    private fun interfaceClosureClassIds(classId: ClassId): Set<ClassId> {
        interfaceClosureByClassId[classId]?.let { return it }
        val memo = interfaceClosureByClassId.toMutableMap()
        val result = collectInterfaceClosure(classId, typeResolver, memo, linkedSetOf(), linkedMapOf())
        interfaceClosureByClassId = memo
        return result
    }

    /**
     * 对齐官方 `TypeManager::IsExtendInheritRelation` 在默认接口成员合并中的用途：
     * 先按两侧目标类型生成泛型映射，再比较完整直接接口及其带实参的传递父接口。
     * 该关系独立于 peer 先后顺序；不能把 I<Int64> 与 I<String> 压成同一个 ClassId。
     */
    fun areExtendsInInheritRelation(firstDeclaration: Any, secondDeclaration: Any): Boolean {
        val first = firstDeclaration as? CfirExtend ?: return false
        val second = secondDeclaration as? CfirExtend ?: return false
        val firstTarget = first.extendedTypeRef.coneTypeOrNull ?: return false
        val secondTarget = second.extendedTypeRef.coneTypeOrNull ?: return false
        val mapping = generateGenericTypeMapping(firstTarget, secondTarget, second.moduleData.session.typeContext) { type ->
            checkNotNull(type.semanticExpandedType(typeResolver)) { "Extend relation types must have a resolved semantic shape" }
        }
        val normalizer = CfirExtendTypeSemanticNormalizer(second, session, typeResolver, includeTypeParameterBounds = false)
        val firstInterfaces = first.superTypeRefs.mapNotNull { it.coneTypeOrNull?.let(mapping::substituteOrSelf) }
        val secondInterfaces = second.superTypeRefs.mapNotNull { it.coneTypeOrNull?.let(mapping::substituteOrSelf) }
        fun closureKeys(type: ConeCangJieType): Set<String> {
            val result = linkedMapOf<String, CfirExtendInheritedInterfaceSemantic>()
            collectInterfaceSemantics(type, normalizer, typeResolver, result, linkedSetOf(), linkedMapOf())
            return result.keys
        }
        for (firstInterface in firstInterfaces) {
            val firstKey = normalizer.semanticKeyOrNull(firstInterface)
            val firstClosure = closureKeys(firstInterface)
            for (secondInterface in secondInterfaces) {
                if (normalizer.semanticKeyOrNull(secondInterface) in firstClosure || firstKey in closureKeys(secondInterface)) return true
            }
        }
        return false
    }

    /**
     * 判断 child extend 的直接接口是否继承 parent extend 的某个直接接口。
     *
     * 该方向对应官方 `DeterminingSkipExtendByInheritanceRelationship`：检查 child 时应收集
     * parent，反向检查 parent 时则跳过 child，不能用对称的继承关系查询替代。
     */
    fun doesExtendInheritFrom(childDeclaration: Any, parentDeclaration: Any): Boolean {
        val child = childDeclaration as? CfirExtend ?: return false
        val parent = parentDeclaration as? CfirExtend ?: return false
        val targetKey = targetKeyOf(child) ?: return false
        if (targetKey != targetKeyOf(parent)) return false
        return hasDirectInterfaceInheritedFrom(
            inheritedInterfaceClassIdsOf(child),
            inheritedInterfaceClassIdsOf(parent),
        )
    }

    /**
     * 判断 `child` 的直接接口中是否存在继承自 `parent` 直接接口的接口。
     */
    private fun hasDirectInterfaceInheritedFrom(
        childInterfaces: List<ClassId>,
        parentInterfaceIds: List<ClassId>,
    ): Boolean {
        if (childInterfaces.isEmpty() || parentInterfaceIds.isEmpty()) {
            return false
        }
        val parentInterfaces = parentInterfaceIds.toSet()
        return childInterfaces.any { childInterface ->
            interfaceClosureClassIds(childInterface).any { it in parentInterfaces }
        }
    }

    /**
     * 对齐官方 `DeterminingSkipExtendByInheritanceRelationship`：
     * 同一目标的两个 extend 如果在不同接口上同时要求“当前在前”和“当前在后”，
     * 或单个接口同时被对方的子接口与父接口夹住，就无法决定检查顺序。
     */
    fun hasUndecidableExtendCheckSequence(declaration: Any): Boolean {
        val current = modelForDeclaration(declaration) ?: return false
        val targetKey = current.targetKey ?: return false
        return modelsForTarget(targetKey).any { other ->
            other.declaration !== current.declaration &&
                hasUndecidableExtendCheckSequence(current, other)
        }
    }

    /**
     * 判断两个同目标 extend 之间是否存在无法决定的接口检查顺序。
     */
    private fun hasUndecidableExtendCheckSequence(
        current: CfirExtendSemanticModel,
        other: CfirExtendSemanticModel,
    ): Boolean {
        var previousOrder: Boolean? = null
        for (currentInterface in current.inheritedInterfaceClassIds) {
            var hasSubImplementation = false
            var hasSuperImplementation = false
            for (otherInterface in other.inheritedInterfaceClassIds) {
                if (otherInterface == currentInterface) continue
                if (otherInterface.isStrictSubtypeOfInterface(currentInterface)) {
                    hasSubImplementation = true
                }
                if (currentInterface.isStrictSubtypeOfInterface(otherInterface)) {
                    hasSuperImplementation = true
                }
            }
            if (hasSubImplementation && hasSuperImplementation) return true
            if (!hasSubImplementation && !hasSuperImplementation) continue

            val currentOrder = hasSubImplementation
            if (previousOrder != null && previousOrder != currentOrder) return true
            previousOrder = currentOrder
        }
        return false
    }

    /**
     * 判断当前接口是否严格继承自指定接口。
     */
    private fun ClassId.isStrictSubtypeOfInterface(superInterface: ClassId): Boolean =
        this != superInterface && superInterface in interfaceClosureByClassId[this].orEmpty()

    /**
     * 判断声明是否是指定 class-like 目标的第一条 extend。
     */
    fun isFirstExtendForTarget(declaration: Any, targetClassId: ClassId): Boolean {
        return isFirstExtendForTarget(declaration, CfirExtendTargetKey.ClassLike(targetClassId))
    }

    /**
     * 判断声明是否是指定目标键的第一条 extend。
     */
    fun isFirstExtendForTarget(declaration: Any, targetKey: CfirExtendTargetKey): Boolean {
        val myModel = modelByDeclaration[declaration] ?: return true
        val allModels = modelsForTarget(targetKey)
        return allModels.firstOrNull() === myModel
    }

    /**
     * 构造保持插入顺序的 ClassId 集合。
     */
    private inline fun buildLinkedSet(build: LinkedHashSet<ClassId>.() -> Unit): Set<ClassId> =
        linkedSetOf<ClassId>().apply(build)

    /**
     * 将单条 extend 声明转换为索引层使用的语义模型。
     */
    private fun CfirExtend.toSemanticModel(
        file: CfirFile,
        declarationIndexInFile: Int,
        resolver: CfirTypeResolver,
    ): CfirExtendSemanticModel {
        val semanticNormalizer = CfirExtendTypeSemanticNormalizer(this, session, resolver)
        val duplicateSemanticNormalizer = CfirExtendTypeSemanticNormalizer(
            extend = this,
            session = session,
            resolver = resolver,
            includeTypeParameterBounds = false,
        )
        val targetClassId = extendedTypeRef.toClassIdOrNull(resolver)
        val targetClass = targetClassId?.let(resolver::resolveClass)
        // 目标键是「这条 extend 属于哪个被扩展类型」的唯一身份。目标未解析时它的语义键
        // 只能由类型文本渲染而来，那不是确定签名——因此不进语义键索引，
        // 与 `modelsByTargetKey` 的 `targetKey != null` 门禁保持一致
        // （官方 `UpdateExtendMap` 对目标不正确的 extend 直接 `continue`，
        // `external/cangjie_compiler/src/Sema/TypeCheckExtend.cpp:371-373`）。
        val targetKey = extendedTypeRef.toExtendTargetKeyOrNull(resolver)
        val inheritedInterfaces = superTypeRefs.map { superTypeRef ->
            CfirExtendInheritedInterfaceSemantic(
                classId = superTypeRef.toDirectInterfaceClassIdOrNull(resolver),
                semanticKey = semanticNormalizer.semanticKeyOrNull(superTypeRef) ?: superTypeRef.toString(),
            )
        }
        val inheritedInterfaceClassIds = inheritedInterfaces.mapNotNull { it.classId }
        val inheritedInterfaceSemanticKeys = inheritedInterfaces.map { it.semanticKey }
        val duplicateInterfaceSemanticKeys = superTypeRefs.map { superTypeRef ->
            duplicateSemanticNormalizer.semanticKeyOrNull(superTypeRef) ?: superTypeRef.toString()
        }
        val inheritedInterfaceClosure = superTypeRefs.collectInterfaceClosureSemantics(semanticNormalizer, resolver)
        return CfirExtendSemanticModel(
            declaration = this,
            containingFile = file,
            packageFqName = file.packageDirective.packageFqName,
            fileName = file.name,
            declarationIndexInFile = declarationIndexInFile,
            targetKey = targetKey,
            targetSemanticKey = targetKey?.let { semanticNormalizer.semanticKeyOrNull(extendedTypeRef) },
            duplicateTargetSemanticKey = targetKey?.let { duplicateSemanticNormalizer.semanticKeyOrNull(extendedTypeRef) },
            declaredTargetKey = extendedTypeRef.toDeclaredExtendTargetKeyOrNull(),
            targetClassId = targetClassId,
            declaredTargetClassId = extendedTypeRef.toDeclaredClassIdOrNull(),
            targetClassKind = targetClass?.classKindOrNull(),
            inheritedInterfaces = inheritedInterfaces,
            inheritedInterfaceClassIds = inheritedInterfaceClassIds,
            inheritedInterfaceSemanticKeys = inheritedInterfaceSemanticKeys,
            duplicateInterfaceSemanticKeys = duplicateInterfaceSemanticKeys,
            inheritedInterfaceClosure = inheritedInterfaceClosure,
            origin = origin.toExtendSemanticOrigin(),
        )
    }

    /**
     * 建立官方重复接口检查所需的 occurrence 索引。
     *
     * 只有已经解析成有效 interface 的直接引用进入索引；非 interface 的主诊断仍由
     * declaration checker 负责，但不会凭空制造重复接口 occurrence。每个目标身份的
     * occurrence 顺序继承 [semanticModelComparator] 的稳定源码顺序，再保持 supertype
     * 列表顺序，从而可唯一选择官方最后一次实现位置。
     */
    private fun buildDuplicateInterfaceOccurrences(
        models: List<CfirExtendSemanticModel>,
    ): Map<CfirExtend, Map<Int, CfirExtendInterfaceOccurrence>> {
        data class IndexedOccurrence(
            val declaration: CfirExtend,
            val superTypeIndex: Int,
            val classId: ClassId,
            val semanticKey: String,
            val duplicateSemanticKey: String,
        )

        val occurrencesByTarget = linkedMapOf<String, MutableList<IndexedOccurrence>>()
        for (model in models) {
            // 官方 duplicate-interface 检查只遍历 extend 关系表里的条目（目标类型有效）
            // （`external/cangjie_compiler/src/Sema/TypeCheckExtend.cpp:286-323`）；
            // 目标类型错误的 extend 在 `UpdateExtendMap` 里已被跳过，不会参与重复判定。
            // 这里同一门禁：没有目标键的 extend（含头部未解析）不产生 occurrence，
            // 避免两条诊断文本相同的错误目标被误判成「重复实现同一接口」。
            if (model.targetKey == null) continue
            val duplicateTargetKey = model.duplicateTargetSemanticKey ?: continue
            for ((index, inheritedInterface) in model.inheritedInterfaces.withIndex()) {
                val classId = inheritedInterface.classId ?: continue
                val duplicateInterfaceKey = model.duplicateInterfaceSemanticKeys.getOrNull(index) ?: continue
                occurrencesByTarget.getOrPut(duplicateTargetKey) { mutableListOf() } += IndexedOccurrence(
                    declaration = model.declaration,
                    superTypeIndex = index,
                    classId = classId,
                    semanticKey = inheritedInterface.semanticKey,
                    duplicateSemanticKey = duplicateInterfaceKey,
                )
            }
        }

        val result = linkedMapOf<CfirExtend, MutableMap<Int, CfirExtendInterfaceOccurrence>>()
        for (targetOccurrences in occurrencesByTarget.values) {
            for (interfaceOccurrences in targetOccurrences.groupBy { it.duplicateSemanticKey }.values) {
                val lastOccurrence = interfaceOccurrences.last()
                for (occurrence in interfaceOccurrences) {
                    result.getOrPut(occurrence.declaration) { linkedMapOf() }[occurrence.superTypeIndex] =
                        CfirExtendInterfaceOccurrence(
                            superTypeIndex = occurrence.superTypeIndex,
                            classId = occurrence.classId,
                            semanticKey = occurrence.semanticKey,
                            duplicateSemanticKey = occurrence.duplicateSemanticKey,
                            occurrenceCount = interfaceOccurrences.size,
                            isLastOccurrence = occurrence === lastOccurrence,
                        )
                }
            }
        }
        return result.mapValues { (_, occurrences) -> occurrences.toMap() }
    }

    /**
     * extend 模型稳定排序器。
     */
    private val semanticModelComparator = compareBy<CfirExtendSemanticModel>(
        { it.packageFqName.asString() },
        { it.fileName },
        { it.declarationIndexInFile },
        { it.targetKey?.toString() ?: "" },
        { it.targetSemanticKey ?: "" },
        { it.inheritedInterfaceSemanticKeys.joinToString(separator = "|") },
    )

    /**
     * 构建接口闭包缓存。
     *
     * 键为接口 ClassId，值为“自身 + 所有父接口”的传递闭包。
     * orphan rule 与 duplicate 检查都依赖这里的统一语义，不能退化成仅看直接父接口。
     */
    private fun buildInterfaceClosureMap(
        models: List<CfirExtendSemanticModel>,
        resolver: CfirTypeResolver,
    ): Map<ClassId, Set<ClassId>> {
        val interfaceIds = models
            .asSequence()
            .flatMap { model -> model.inheritedInterfaceClassIds.asSequence() }
            .toSortedSet(compareBy(ClassId::asString))
        if (interfaceIds.isEmpty()) return emptyMap()

        val memo = linkedMapOf<ClassId, Set<ClassId>>()
        val validityMemo = linkedMapOf<ClassId, Boolean>()
        for (interfaceId in interfaceIds) {
            collectInterfaceClosure(interfaceId, resolver, memo, linkedSetOf(), validityMemo)
        }
        return memo
    }

    /**
     * 读取单个接口中默认实现不依赖接口类型参数的成员。
     */
    private fun buildDefaultIndependentMembersForInterface(
        interfaceId: ClassId,
        resolver: CfirTypeResolver,
    ): List<Name> {
        val interfaceDeclaration = resolver.resolveClass(interfaceId) as? CfirInterface ?: return emptyList()
        if (interfaceDeclaration.classKindOrNull() != CfirClassKind.INTERFACE) return emptyList()
        val typeParameters = interfaceDeclaration.typeParametersOrEmpty()
        if (typeParameters.isEmpty()) return emptyList()

        return interfaceDeclaration.declarations
            .asSequence()
            .filter { declaration -> declaration.hasDefaultImplementation() }
            .filter { declaration -> declaration.doesNotDependOnTypeParameters(typeParameters) }
            .mapNotNull { declaration -> declaration.memberNameOrNull() }
            .toList()
    }

    /**
     * 收集一组 supertype 引用连同其传递父接口的实例化接口语义。
     *
     * 该闭包供全部 extend 规则共享，泛型实参不同的接口实例不会被误判为同一个。
     */
    private fun List<CfirTypeRef>.collectInterfaceClosureSemantics(
        semanticNormalizer: CfirExtendTypeSemanticNormalizer,
        resolver: CfirTypeResolver,
    ): List<CfirExtendInheritedInterfaceSemantic> {
        val result = linkedMapOf<String, CfirExtendInheritedInterfaceSemantic>()
        val visiting = linkedSetOf<String>()
        val validityMemo = linkedMapOf<ClassId, Boolean>()
        for (superTypeRef in this) {
            val supertype = superTypeRef.coneTypeOrNull?.semanticExpandedType(resolver) ?: continue
            collectInterfaceSemantics(
                interfaceType = supertype,
                semanticNormalizer = semanticNormalizer,
                resolver = resolver,
                result = result,
                visiting = visiting,
                validityMemo = validityMemo,
            )
        }
        return result.values.toList()
    }

    /**
     * 递归收集目标类自身接口及其父接口的语义键。
     */
    private fun collectInterfaceSemantics(
        interfaceType: ConeCangJieType,
        semanticNormalizer: CfirExtendTypeSemanticNormalizer,
        resolver: CfirTypeResolver,
        result: MutableMap<String, CfirExtendInheritedInterfaceSemantic>,
        visiting: MutableSet<String>,
        validityMemo: MutableMap<ClassId, Boolean>,
    ) {
        // key、声明查找和父边代换必须使用同一个真实类型；只展开 key 会在 alias 声明处截断闭包。
        val semanticInterfaceType = interfaceType.semanticExpandedType(resolver) ?: return
        val semanticKey = semanticNormalizer.semanticKeyOrNull(semanticInterfaceType)
        if (!visiting.add(semanticKey)) return

        val lookupType = semanticInterfaceType as? ConeLookupTagBasedType
        val classId = lookupType?.classIdOrPrimitiveClassId
        val declaration = classId?.let(resolver::resolveClass)
        if (
            declaration?.classKindOrNull() == CfirClassKind.INTERFACE &&
            !declaration.isSemanticallyValidInterfaceForClosure(resolver, validityMemo, linkedSetOf())
        ) {
            visiting.remove(semanticKey)
            return
        }
        if (classId != null && declaration?.classKindOrNull() == CfirClassKind.INTERFACE) {
            result.putIfAbsent(
                semanticKey,
                CfirExtendInheritedInterfaceSemantic(
                    classId = classId,
                    semanticKey = semanticKey,
                ),
            )
        }

        if (lookupType == null || declaration == null) {
            visiting.remove(semanticKey)
            return
        }
        val substitutor = declaration.createDeclarationTypeSubstitutor(lookupType)
        for (superTypeRef in declaration.superTypeRefsOrEmpty()) {
            val supertype = superTypeRef.coneTypeOrNull ?: continue
            collectInterfaceSemantics(
                interfaceType = substitutor.substituteOrSelf(supertype),
                semanticNormalizer = semanticNormalizer,
                resolver = resolver,
                result = result,
                visiting = visiting,
                validityMemo = validityMemo,
            )
        }
        visiting.remove(semanticKey)
    }

    /**
     * 为声明类型参数和具体使用类型实参创建替换器。
     */
    private fun CfirTypeParameterRefsOwner.createDeclarationTypeSubstitutor(
        type: ConeCangJieType,
    ): ConeSubstitutor {
        val lookupType = type as? ConeLookupTagBasedType ?: return ConeSubstitutor.Empty
        if (typeParameters.isEmpty() || typeParameters.size != lookupType.typeArguments.size) {
            return ConeSubstitutor.Empty
        }
        val substitutions = typeParameters.zip(lookupType.typeArguments).associate { (typeParameter, argument) ->
            typeParameter.symbol.toLookupTag() as TypeConstructorMarker to argument.type
        }
        return createTypeSubstitutorByTypeConstructor(substitutions, (this as CfirDeclaration).moduleData.session.typeContext, false)
    }

    /**
     * 递归收集指定接口的“自身 + 父接口”闭包。
     */
    private fun collectInterfaceClosure(
        classId: ClassId,
        resolver: CfirTypeResolver,
        memo: MutableMap<ClassId, Set<ClassId>>,
        visiting: MutableSet<ClassId>,
        validityMemo: MutableMap<ClassId, Boolean>,
    ): Set<ClassId> {
        memo[classId]?.let { cached -> return cached }
        if (!visiting.add(classId)) return emptySet()

        val declaration = resolver.resolveClass(classId)
        val result = linkedSetOf<ClassId>()
        val declarationKind = declaration?.classKindOrNull()
        if (declarationKind == CfirClassKind.INTERFACE) {
            if (!declaration.isSemanticallyValidInterfaceForClosure(resolver, validityMemo, linkedSetOf())) {
                visiting.remove(classId)
                memo[classId] = emptySet()
                return emptySet()
            }
            result += classId
        }

        for (superTypeRef in declaration.superTypeRefsOrEmpty()) {
            val superClassId = if (declarationKind == CfirClassKind.INTERFACE) {
                superTypeRef.toDirectInterfaceClassIdOrNull(resolver)
            } else {
                superTypeRef.toClassIdOrNull(resolver)
            } ?: continue
            result += collectInterfaceClosure(superClassId, resolver, memo, visiting, validityMemo)
        }

        visiting.remove(classId)
        memo[classId] = result
        return result
    }

    /** 从已解析类型引用中抽取 alias 展开后的真实 class id。 */
    private fun CfirTypeRef.toClassIdOrNull(resolver: CfirTypeResolver): ClassId? {
        val coneType = (this as? CfirResolvedTypeRef)?.coneType ?: return null
        return coneType.semanticExpandedType(resolver)?.classIdOrPrimitiveClassId
    }

    /**
     * 从已解析类型引用中抽取源码声明的 class id。
     *
     * 该信息只服务引用/可见性元数据；所有规则索引均使用 [toClassIdOrNull] 的真实目标。
     */
    private fun CfirTypeRef.toDeclaredClassIdOrNull(): ClassId? {
        val coneType = (this as? CfirResolvedTypeRef)?.coneType ?: return null
        val abbreviatedTypeAlias = coneType.abbreviatedType as? ConeTypeAliasType
        if (abbreviatedTypeAlias != null) return abbreviatedTypeAlias.classId
        if (coneType is ConeTypeAliasType) return coneType.classId
        return coneType.classIdOrPrimitiveClassId
    }

    /**
     * 从 extend 直接 supertype 中抽取可参与接口规则的 ClassId。
     *
     * 只有已经解析成接口形状的类型才能进入 extend 规则索引；非接口或错误类型仍由
     * declaration checker 报告主诊断，索引层不能把它们扩散成 orphan/duplicate 等派生规则。
     */
    private fun CfirTypeRef.toDirectInterfaceClassIdOrNull(resolver: CfirTypeResolver): ClassId? {
        val coneType = (this as? CfirResolvedTypeRef)?.coneType ?: return null
        if (coneType is ConeErrorType) return null

        val classId = toClassIdOrNull(resolver) ?: return null
        val declaration = resolver.resolveClass(classId)
        if (declaration?.classKindOrNull() == CfirClassKind.INTERFACE) return classId
        if (declaration != null && declaration.classKindOrNull() != null) return null
        return classId.takeIf { coneType.isInterfaceTypeShape() }
    }

    /**
     * 判断已解析类型自身是否携带接口形状。
     *
     * 索引单测和部分懒解析路径可能只有 resolved cone type，还没有完整 resolver 声明；
     * 因此直接接口判定需要保留 cone type 中的 interface 标记。
     */
    private fun ConeCangJieType.isInterfaceTypeShape(): Boolean = when (this) {
        is ConeClassLikeType -> isInterface
        is ConeTypeAliasType -> expandedType?.isInterfaceTypeShape() == true
        else -> false
    }

    /**
     * 判断接口声明的父接口列表是否可作为 extend 规则闭包继续传播。
     *
     * 官方 `CheckExtendDecl` 会删除 `Ty::IsTyCorrect` 为假的 inherited type；
     * `TypeManager::GetAllSuperTys` 也会在错误类型上返回空集合。这里在索引层复用同一原则，
     * 避免非法接口继承关系继续污染 orphan rule、重复接口和默认实现冲突等共享规则。
     */
    private fun CfirClassLikeDeclaration.isSemanticallyValidInterfaceForClosure(
        resolver: CfirTypeResolver,
        memo: MutableMap<ClassId, Boolean>,
        visiting: MutableSet<ClassId>,
    ): Boolean {
        if (classKindOrNull() != CfirClassKind.INTERFACE) return false

        val classId = symbol.classId
        memo[classId]?.let { return it }
        if (!visiting.add(classId)) {
            memo[classId] = false
            return false
        }

        val isValid = superTypeRefsOrEmpty().all { superTypeRef ->
            val superClassId = superTypeRef.toDirectInterfaceClassIdOrNull(resolver) ?: return@all false
            val superDeclaration = resolver.resolveClass(superClassId)
            superDeclaration == null ||
                superDeclaration.isSemanticallyValidInterfaceForClosure(resolver, memo, visiting)
        }

        visiting.remove(classId)
        memo[classId] = isValid
        return isValid
    }

    /** 从已解析类型引用中抽取 alias 展开后的 extend 语义目标键。 */
    private fun CfirTypeRef.toExtendTargetKeyOrNull(resolver: CfirTypeResolver): CfirExtendTargetKey? {
        val coneType = (this as? CfirResolvedTypeRef)?.coneType ?: return null
        return coneType.semanticExpandedType(resolver)?.expandedExtendTargetKey
    }

    /** 从已解析类型引用中抽取源码声明目标键。 */
    private fun CfirTypeRef.toDeclaredExtendTargetKeyOrNull(): CfirExtendTargetKey? {
        val coneType = (this as? CfirResolvedTypeRef)?.coneType ?: return null
        return coneType.declaredExtendTargetKey
    }

}

/**
 * 判断声明是否提供了可被 extend 默认成员合并逻辑考虑的默认实现。
 */
private fun org.cangnova.cangjie.cfir.declarations.CfirDeclaration.hasDefaultImplementation(): Boolean = when (this) {
    is CfirFunction -> !status.isAbstract
    is CfirProperty -> !status.isAbstract
    else -> false
}

/**
 * 提取 callable/property 成员名。
 */
private fun org.cangnova.cangjie.cfir.declarations.CfirDeclaration.memberNameOrNull(): Name? = when (this) {
    is CfirFunction -> callableNameOrNull()
    is CfirProperty -> name
    else -> null
}

/**
 * 判断声明类型是否不依赖给定接口类型参数。
 */
private fun org.cangnova.cangjie.cfir.declarations.CfirDeclaration.doesNotDependOnTypeParameters(
    typeParameters: List<CfirTypeParameter>,
): Boolean {
    val typeParameterNames = typeParameters.mapTo(linkedSetOf()) { it.name.asString() }
    if (typeParameterNames.isEmpty()) return true
    val depends = when (this) {
        is CfirFunction -> returnTypeRef.containsAnyTypeParameter(typeParameterNames) ||
            valueParameters.any { parameter -> parameter.returnTypeRef.containsAnyTypeParameter(typeParameterNames) }
        is CfirProperty -> {
            if (returnTypeRef.containsAnyTypeParameter(typeParameterNames)) {
                true
            } else {
                val setterValueParameter = setter?.valueParameters?.firstOrNull()
                setterValueParameter?.returnTypeRef?.containsAnyTypeParameter(typeParameterNames) == true
            }
        }
        else -> false
    }
    return !depends
}

/**
 * 判断类型引用中是否出现指定类型参数名集合。
 */
private fun CfirTypeRef.containsAnyTypeParameter(parameterNames: Set<String>): Boolean {
    val coneType = (this as? CfirResolvedTypeRef)?.coneType ?: return false
    return coneType.containsAnyTypeParameter(parameterNames)
}

/**
 * 在 Cone 类型结构中递归查找指定类型参数名。
 */
private fun org.cangnova.cangjie.cfir.types.ConeCangJieType.containsAnyTypeParameter(parameterNames: Set<String>): Boolean = when (this) {
    is ConeTypeParameterType -> lookupTag.name.asString() in parameterNames
    is ConeClassLikeType -> typeArguments.any { it.containsAnyTypeParameter(parameterNames) }
    is ConeStructType -> typeArguments.any { it.containsAnyTypeParameter(parameterNames) }
    is ConeEnumType -> typeArguments.any { it.containsAnyTypeParameter(parameterNames) }
    is org.cangnova.cangjie.cfir.types.ConeTypeAliasType -> typeArguments.any { it.containsAnyTypeParameter(parameterNames) } ||
        (expandedType?.containsAnyTypeParameter(parameterNames) == true)
    is org.cangnova.cangjie.cfir.types.ConeFunctionType -> parameterTypes.any { it.containsAnyTypeParameter(parameterNames) } ||
        returnType.containsAnyTypeParameter(parameterNames)
    is org.cangnova.cangjie.cfir.types.ConeTupleType -> elementTypes.any { it.containsAnyTypeParameter(parameterNames) }
    is org.cangnova.cangjie.cfir.types.ConeVArrayType -> elementType.containsAnyTypeParameter(parameterNames)
    is org.cangnova.cangjie.cfir.types.ConePointerType -> pointeeType.containsAnyTypeParameter(parameterNames)
    is org.cangnova.cangjie.cfir.types.ConeIntersectionType -> intersectedTypes.any { it.containsAnyTypeParameter(parameterNames) }
    is org.cangnova.cangjie.cfir.types.ConeUnionType -> unionTypes.any { it.containsAnyTypeParameter(parameterNames) }
    else -> arrayElementType?.containsAnyTypeParameter(parameterNames) == true
}

/**
 * 在类型投影中递归查找指定类型参数名。
 */
private fun ConeTypeProjection.containsAnyTypeParameter(parameterNames: Set<String>): Boolean {
    return type.containsAnyTypeParameter(parameterNames)
}

/**
 * 抽取 class-like 声明在 extend 语义中使用的类别。
 */
private fun CfirClassLikeDeclaration.classKindOrNull(): CfirClassKind? = when (this) {
    is CfirPrimitiveTypeDeclaration -> CfirClassKind.CLASS
    is CfirClass -> CfirClassKind.CLASS
    is CfirInterface -> CfirClassKind.INTERFACE
    is CfirStruct -> CfirClassKind.STRUCT
    is CfirEnum -> CfirClassKind.ENUM
    else -> null
}

/**
 * 返回 class-like 声明的类型参数列表；不携带类型参数的声明返回空列表。
 */
private fun CfirClassLikeDeclaration.typeParametersOrEmpty(): List<CfirTypeParameter> = when (this) {
    is CfirPrimitiveTypeDeclaration -> emptyList()
    is CfirClass -> typeParameters
    is CfirInterface -> typeParameters
    is CfirStruct -> typeParameters
    is CfirEnum -> typeParameters
    else -> emptyList()
}

/**
 * 返回 class-like 声明的父类型引用列表；空声明或不支持父类型的声明返回空列表。
 */
private fun CfirClassLikeDeclaration?.superTypeRefsOrEmpty(): List<CfirTypeRef> = when (this) {
    is CfirClass -> superTypeRefs
    is CfirInterface -> superTypeRefs
    is CfirStruct -> superTypeRefs
    is CfirEnum -> superTypeRefs
    else -> emptyList()
}
