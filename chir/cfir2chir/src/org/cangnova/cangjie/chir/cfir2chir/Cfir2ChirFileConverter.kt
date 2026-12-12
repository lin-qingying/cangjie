package org.cangnova.cangjie.chir.cfir2chir

import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirCodeFragment
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirErrorFunction
import org.cangnova.cangjie.cfir.declarations.CfirErrorNamedValue
import org.cangnova.cangjie.cfir.declarations.CfirErrorPrimaryConstructor
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirInvalidDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirPrimitiveTypeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.expressions.CfirConstantValueExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.patterns.wholeValueBindingOrNull
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirInterfaceDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirPropertyDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration as CfirDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirDeclaration as ChirDeclaration
import org.cangnova.cangjie.cfir.symbols.CfirThisOwnerSymbol

/**
 * 负责单个 CFIR 文件的声明 header 登记和顶层声明转换。
 */
internal class Cfir2ChirFileConverter(
    /**
     * 本次 package 转换共享的组件集合。
     */
    private val components: Cfir2ChirComponents,
    /**
     * 当前转换所属的包名。
     */
    private val packageName: String,
) {
    /**
     * 共享声明存储，负责跨文件/跨函数查询 CHIR header。
     */
    private val storage: Cfir2ChirDeclarationStorage = components.declarationStorage

    /**
     * 共享类型映射器。
     */
    private val typeMapper: Cfir2ChirTypeMapper = components.typeMapper

    /**
     * 注册文件 module 骨架以及该文件内所有可引用声明 header。
     */
    fun registerFileAndDeclarations(file: CfirFile) {
        storage.registerModule(
            file,
            ChirModule(
                semanticId = Cfir2ChirIds.moduleId(file),
                name = Cfir2ChirIds.moduleName(file),
                declarations = emptyList(),
            ),
        )
        file.declarations.forEach { declaration -> registerDeclarationHeaders(declaration, receiverOwner = null) }
    }

    /**
     * 将已经登记 header 的 CFIR 文件转换为完整 CHIR module。
     */
    fun convertFile(file: CfirFile): ChirModule {
        val declarations =
            file.declarations
                .filterNot(::isPackageGlobalDeclaration)
                .mapNotNull { convertDeclaration(it, topLevel = true) }
        return ChirModule(
            semanticId = Cfir2ChirIds.moduleId(file),
            name = Cfir2ChirIds.moduleName(file),
            declarations = declarations,
        )
    }

    /**
     * Convert package-scope storage declarations. They live in ChirPackageMembers,
     * not in a file module, so every source global has one canonical owner.
     */
    fun convertPackageGlobalVariables(file: CfirFile): List<DefaultChirVariableDeclaration> =
        file.declarations.flatMap { declaration ->
            when (declaration) {
                is CfirFieldVariable -> {
                    if (declaration.isPackageGlobal()) {
                        listOf(convertVariableDefinition(declaration, topLevel = true))
                    } else {
                        emptyList()
                    }
                }

                is CfirPatternVariable -> {
                    if (!declaration.isPackageGlobal()) {
                        emptyList()
                    } else {
                        val bindings = declaration.pattern.bindingVariables()
                        if (declaration.initializer != null && declaration.pattern.wholeValueBindingOrNull() == null) {
                            throw Cfir2ChirConversionException(
                                "package destructuring initializer requires explicit tuple binding lowering",
                                declaration,
                            )
                        }
                        bindings.map { convertVariableDefinition(it, topLevel = true) }
                    }
                }

                else -> {
                    emptyList()
                }
            }
        }

    private fun isPackageGlobalDeclaration(declaration: CfirDeclaration): Boolean =
        when (declaration) {
            is CfirFieldVariable -> declaration.isPackageGlobal()
            is CfirPatternVariable -> declaration.isPackageGlobal()
            else -> false
        }

    private fun CfirFieldVariable.isPackageGlobal(): Boolean = !isLocal && symbol.callableId.classId == null

    private fun CfirPatternVariable.isPackageGlobal(): Boolean = !isLocal && symbol.callableId.classId == null

    /**
     * 递归登记声明 header，保证函数体转换前所有可调用/变量符号已经可查。
     */
    private fun registerDeclarationHeaders(
        declaration: CfirDeclaration,
        receiverOwner: CfirThisOwnerSymbol<*>?,
    ) {
        when (declaration) {
            is CfirFunction -> registerFunctionHeader(declaration, receiverOwner)
            is CfirEnumConstructor -> registerEnumConstructorHeader(declaration)
            is CfirProperty -> {
                registerVariableHeader(declaration)
                declaration.getter?.let { registerDeclarationHeaders(it, receiverOwner) }
                declaration.setter?.let { registerDeclarationHeaders(it, receiverOwner) }
            }

            is CfirPatternVariable -> {
                declaration.pattern.bindingVariables().forEach(::registerVariableHeader)
            }

            is CfirVariable -> {
                registerVariableHeader(declaration)
            }

            is CfirCodeFragment -> {
                Unit
            }

            is CfirClassDeclaration -> {
                val ownerId = components.declarationId(declaration.symbol)
                if (declaration is CfirClass || declaration is CfirStruct || declaration is CfirInterface) {
                    storage.registerConstructibleType(declaration)
                }
                var constructorIndex = 0
                declaration.declarations.forEach { member ->
                    when {
                        member is CfirConstructor && member.status.isStatic -> {
                            // Static initializer bodies belong to the package initialization schedule,
                            // never to the instance constructor lookup table.
                            if (declaration !is CfirClass && declaration !is CfirStruct) {
                                throw Cfir2ChirConversionException("static initializer requires a class or struct owner", member)
                            }
                        }
                        member is CfirConstructor && (declaration is CfirClass || declaration is CfirStruct) -> {
                            registerFunctionHeader(
                                member,
                                receiverOwner = declaration.symbol,
                                constructorId = Cfir2ChirIds.generatedId("constructor", ownerId, constructorIndex++),
                                constructedTypeId = ownerId,
                            )
                        }
                        member is CfirFieldVariable -> {
                            registerVariableHeader(member, ownerId)
                        }
                        else -> registerDeclarationHeaders(member, declaration.symbol)
                    }
                }
            }

            is CfirExtend -> {
                declaration.declarations.forEach { member -> registerDeclarationHeaders(member, declaration.symbol) }
            }

            else -> {
                Unit
            }
        }
    }

    /**
     * 登记普通 CFIR 函数的 CHIR 函数 header。
     */
    internal fun registerFunctionHeader(
        function: CfirFunction,
        receiverOwner: CfirThisOwnerSymbol<*>? = null,
        constructorId: ChirSemanticId? = null,
        constructedTypeId: ChirSemanticId? = null,
    ) {
        if (storage.hasFunctionHeader(function.symbol)) return
        val functionId = constructorId ?: components.callableId(function)
        val parameters = function.valueParameters.map { parameter ->
            convertValueParameter(functionId, parameter)
        }
        val receiverType = function.dispatchReceiverType?.let(typeMapper::mapConeTypeRef)
            ?: if (function is CfirConstructor) typeMapper.mapTypeRef(function.returnTypeRef) else null
        val dispatchReceiverParameter = if (constructedTypeId == null) components.dispatchReceiverParameter(function, functionId) else null
        val header = ChirFunctionHeader(
            semanticId = functionId,
            name = function.nameForChir(),
            returnType = if (function is CfirConstructor) ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
                else typeMapper.mapTypeRef(function.returnTypeRef),
            parameters = parameters,
            dispatchReceiverParameter = dispatchReceiverParameter,
            receiverOwnerSymbol = receiverOwner,
            receiverType = receiverType,
            constructedTypeId = constructedTypeId,
            ownerType = receiverOwner?.let(components::ownerType),
            isStatic = function.status.isStatic,
            isAbstract = function.status.isAbstract,
            genericTypeParameters = typeMapper.mapTypeParameters(function.typeParameters),
        )
        storage.registerFunctionHeader(function.symbol, header)
    }

    /**
     * 登记 enum constructor 的 CHIR 函数 header。
     */
    private fun registerEnumConstructorHeader(constructor: CfirEnumConstructor) {
        if (storage.hasFunctionHeader(constructor.symbol)) return
        val functionId = components.declarationId(constructor.symbol)
        val parameters = constructor.valueParameters.map { parameter ->
            convertValueParameter(functionId, parameter)
        }
        storage.registerFunctionHeader(
            constructor.symbol,
            ChirFunctionHeader(
                semanticId = functionId,
                name = constructor.name.asString(),
                returnType = typeMapper.mapTypeRef(constructor.returnTypeRef),
                parameters = parameters,
                receiverType = constructor.dispatchReceiverType?.let(typeMapper::mapConeTypeRef),
            ),
        )
    }

    /**
     * 登记属性、字段或局部变量的 CHIR 变量 header。
     */
    private fun registerVariableHeader(variable: CfirCallableDeclaration, memberOwnerId: ChirSemanticId? = null) {
        val declaration =
            when (variable) {
                is CfirProperty -> variable.toChirPropertyDeclaration()

                is CfirVariable -> variable.toChirVariableDeclaration().copy(
                    staticOwnerId = memberOwnerId?.takeIf { variable is CfirFieldVariable && variable.status.isStatic },
                )

                is CfirErrorNamedValue -> throw Cfir2ChirConversionException(
                    "error CFIR named value cannot be lowered to CHIR: ${variable.diagnostic.reason}",
                    variable,
                )

                else -> return
            }
        storage.registerVariable(
            variable.symbol,
            ChirVariableHeader(
                declaration = declaration,
                isPackageGlobal = memberOwnerId == null && variable is CfirVariable &&
                    !variable.isLocal && variable.symbol.callableId.classId == null,
            ),
        )
    }

    /**
     * 将 CFIR 值参数转换为 CHIR 变量声明并登记参数 header。
     */
    private fun convertValueParameter(
        ownerFunctionId: org.cangnova.cangjie.chir.core.identity.ChirSemanticId,
        parameter: CfirValueParameter,
    ): ChirVariableDeclaration {
        val declaration =
            DefaultChirVariableDeclaration(
                semanticId = ChirSemanticId("${ownerFunctionId.value}:parameter:${parameter.name.asString()}"),
                name = parameter.name.asString(),
                type = typeMapper.mapTypeRef(parameter.returnTypeRef),
                mutable = parameter.isVar,
            )
        storage.registerParameter(
            parameter.symbol,
            ChirParameterHeader(
                declaration = declaration,
                ownerFunctionId = ownerFunctionId,
            ),
        )
        return declaration
    }

    /**
     * 将单个 CFIR 声明转换为 CHIR 声明。
     *
     * Constructors are lowered with their owning type.
     */
    private fun convertDeclaration(declaration: CfirDeclaration, topLevel: Boolean): ChirDeclaration? =
        when (declaration) {
            is CfirErrorFunction -> throw Cfir2ChirConversionException(
                "error CFIR function cannot be lowered to CHIR: ${declaration.diagnostic.reason}",
                declaration,
            )
            is CfirErrorPrimaryConstructor -> throw Cfir2ChirConversionException(
                "error CFIR primary constructor cannot be lowered to CHIR: ${declaration.diagnostic.reason}",
                declaration,
            )
            is CfirFunction -> convertFunction(declaration)
            is CfirEnumConstructor -> convertEnumConstructor(declaration)
            is CfirProperty -> declaration.toChirPropertyDeclaration()
            is CfirPatternVariable -> throw Cfir2ChirConversionException(
                "pattern variables must be lowered through their binding declarations", declaration,
            )
            is CfirVariable -> convertVariableDefinition(declaration, topLevel)
            is CfirCodeFragment -> convertCodeFragment(declaration)
            is CfirPrimitiveTypeDeclaration -> DefaultChirTypeDeclaration(
                semanticId = components.declarationId(declaration.symbol),
                name = declaration.name.asString(),
                typeParameters = declaration.typeParameters.map { it.symbol.name.asString() },
                typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                attributes = setOf(
                    ChirStringAttribute("cfir.kind", "primitiveType"),
                    ChirStringAttribute("cfir.primitive.kind", declaration.kind.name),
                ),
            )
            is CfirInterface -> DefaultChirClassDeclaration(
                semanticId = components.declarationId(declaration.symbol),
                name = declaration.name.asString(),
                typeDeclarationId = declaration.symbol.classId.toChirTypeDeclarationId(),
                typeParameters = declaration.typeParameters.map { it.name.asString() },
                typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                implementedTypes = declaration.superTypeRefs.map { ref ->
                    resolveHierarchyEdge(ref, declaration)
                    typeMapper.mapHierarchyTypeRef(ref)
                },
                memberDeclarations = declaration.declarations.mapNotNull(::convertMemberDeclaration),
                attributes = setOf(ChirStringAttribute("cfir.kind", "interface")),
                isInterface = true,
            )
            is CfirClass -> {
                val (implementedTypeRefs, superclassTypeRefs) = declaration.superTypeRefs.partition(
                    typeMapper::isInterfaceHierarchyType,
                )
                if (superclassTypeRefs.size > 1) {
                    throw Cfir2ChirConversionException(
                        "class ${declaration.name} has more than one resolved superclass type",
                        declaration,
                    )
                }
                DefaultChirClassDeclaration(
                    semanticId = components.declarationId(declaration.symbol),
                    name = declaration.name.asString(),
                    typeDeclarationId = declaration.symbol.classId.toChirTypeDeclarationId(),
                    typeParameters = declaration.typeParameters.map { it.name.asString() },
                    typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                    superTypes = superclassTypeRefs.map(typeMapper::mapHierarchyTypeRef),
                    implementedTypes = implementedTypeRefs.map { ref ->
                        resolveHierarchyEdge(ref, declaration)
                        typeMapper.mapHierarchyTypeRef(ref)
                    },
                    memberDeclarations = convertConstructibleMembers(declaration),
                    directSuperclassId = directSuperclass(declaration)?.let { components.declarationId(it.symbol) },
                )
            }
            is CfirStruct -> {
                val members = convertConstructibleMembers(declaration)
                DefaultChirStructDeclaration(
                    semanticId = components.declarationId(declaration.symbol),
                    name = declaration.name.asString(),
                    typeDeclarationId = declaration.symbol.classId.toChirTypeDeclarationId(),
                    typeParameters = declaration.typeParameters.map { it.name.asString() },
                    typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                    fieldDeclarations = members.filterIsInstance<ChirVariableDeclaration>().filter { it.staticOwnerId == null },
                    memberDeclarations = members,
                )
            }
            is CfirEnum -> DefaultChirEnumDeclaration(
                semanticId = components.declarationId(declaration.symbol),
                name = declaration.name.asString(),
                typeDeclarationId = declaration.symbol.classId.toChirTypeDeclarationId(),
                typeParameters = declaration.typeParameters.map { it.name.asString() },
                typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                cases = declaration.declarations.filterIsInstance<CfirEnumConstructor>().map { it.name.asString() },
                memberDeclarations = declaration.declarations.mapNotNull(::convertMemberDeclaration),
                attributes = setOf(ChirStringAttribute("cfir.enum.kind", if (declaration.isRefEnum) "ref" else "value")),
            )
            is CfirExtend -> DefaultChirExtendDeclaration(
                semanticId = components.declarationId(declaration.symbol),
                name = declaration.extendedTypeRef.renderNameForDeclaration(),
                targetType = typeMapper.mapTypeRef(declaration.extendedTypeRef),
                extendedTypes = declaration.superTypeRefs.map(typeMapper::mapHierarchyTypeRef),
                typeParameters = declaration.typeParameters.map { it.name.asString() },
                typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                memberDeclarations = declaration.declarations.mapNotNull(::convertMemberDeclaration),
            )
            is CfirTypeAlias -> DefaultChirTypeDeclaration(
                semanticId = components.declarationId(declaration.symbol),
                name = declaration.name.asString(),
                typeParameters = declaration.typeParameters.map { it.name.asString() },
                typeParameterTypes = typeMapper.mapTypeParameters(declaration.typeParameters),
                attributes = setOf(ChirStringAttribute("cfir.expandedType", declaration.expandedTypeRef.renderNameForDeclaration())),
            )
            is CfirTypeParameter -> DefaultChirTypeDeclaration(
                semanticId = components.declarationId(declaration.symbol),
                name = declaration.name.asString(),
                typeParameters = emptyList(),
                attributes = declaration.bounds.mapIndexedTo(linkedSetOf()) { index, bound ->
                    ChirStringAttribute("cfir.bound.$index", bound.renderNameForDeclaration())
                },
            )
            is CfirInvalidDeclaration -> throw Cfir2ChirConversionException(
                "invalid CFIR declaration cannot be lowered to CHIR: ${declaration.reason}",
                declaration,
            )
            else -> throw Cfir2ChirConversionException(
                "unsupported top-level CFIR declaration for CHIR lowering: ${declaration::class.qualifiedName}",
                declaration,
            )
        }

    /**
     * 转换 class-like 或 extend 的成员声明，enum constructor 已在 enum case 列表中表达。
     */
    private fun convertMemberDeclaration(declaration: CfirDeclaration): ChirDeclaration? =
        if (declaration is CfirEnumConstructor) null else convertDeclaration(declaration, topLevel = false)

    /**
     * Instance storage is declared without a static constant. Its initializer is
     * executable code at the start of each non-delegating constructor.
     */
    private fun convertConstructibleMembers(owner: CfirClassDeclaration): List<ChirDeclaration> {
        val ownerId = components.declarationId(owner.symbol)
        val fields = owner.declarations.filterIsInstance<CfirFieldVariable>()
            .filter { !it.status.isStatic && !it.isLocal }
        val initializers = fields.mapNotNull { field ->
            field.initializer?.let {
                Cfir2ChirInstanceInitializer(components.declarationId(field.symbol), it, field.returnTypeRef)
            }
        }
        val constructors = owner.declarations.filterIsInstance<CfirConstructor>().filterNot { it.status.isStatic }
        if (initializers.isNotEmpty() && constructors.isEmpty()) {
            throw Cfir2ChirConversionException("instance initialization requires a resolved constructor declaration", owner)
        }
        val parent = (owner as? CfirClass)?.let(::directSuperclass)
        val parentId = parent?.let { components.declarationId(it.symbol) }
        return owner.declarations.mapNotNull { member ->
            when {
                member is CfirErrorPrimaryConstructor -> throw Cfir2ChirConversionException(
                    "error CFIR primary constructor cannot be lowered: ${member.diagnostic.reason}", member,
                )
                member is CfirConstructor && member.status.isStatic -> null
                member is CfirConstructor -> {
                    val header = storage.getFunctionHeader(member.symbol)
                    val explicit = member.body?.statements?.firstOrNull() as? CfirFunctionCall
                    val implicitSuper = if (parent != null && explicit?.origin?.isConstructorDelegation != true) {
                        parent.declarations.filterIsInstance<CfirConstructor>()
                            .filter { !it.status.isStatic && it.valueParameters.isEmpty() }
                            .singleOrNull()?.let { storage.getFunctionHeader(it.symbol) }
                            ?: throw Cfir2ChirConversionException("implicit super requires a unique resolved zero-argument constructor", member)
                    } else null
                    val declaration = Cfir2ChirFunctionBodyConverter(
                        components = components,
                        packageName = packageName,
                        function = member,
                        header = header,
                        constructedTypeId = ownerId,
                        instanceInitializers = initializers,
                        directSuperclassId = parentId,
                        implicitSuper = implicitSuper,
                    ).convert()
                    storage.registerFunction(member.symbol, declaration)
                    declaration
                }
                member is CfirFieldVariable && member in fields -> member.toChirVariableDeclaration()
                else -> convertMemberDeclaration(member)
            }
        }
    }

    /** Resolve the canonical superclass identity using already registered CFIR declarations. */
    private fun directSuperclass(owner: CfirClass): CfirClass? {
        val parents = owner.superTypeRefs.mapNotNull { ref ->
            val type = (ref as? CfirResolvedTypeRef)?.coneType
                ?: throw Cfir2ChirConversionException("unresolved superclass type", owner)
            when {
                type == ConeAnyType -> null
                type is ConeClassLikeType && type.isInterface -> null
                type is ConeClassLikeType -> resolveHierarchyEdge(ref, owner) as? CfirClass
                    ?: throw Cfir2ChirConversionException("superclass must resolve to a concrete class declaration: ${type.classId}", owner)
                else -> throw Cfir2ChirConversionException("unsupported concrete superclass type", owner)
            }
        }
        if (parents.size > 1) throw Cfir2ChirConversionException("multiple concrete superclasses", owner)
        return parents.singleOrNull()
    }

    /**
     * Import dependency hierarchy declarations, never a fabricated empty class inferred from a name.
     * Register callable signatures and field storage, without lowering dependency bodies.
     */
    private fun resolveHierarchyEdge(ref: org.cangnova.cangjie.cfir.types.CfirTypeRef, owner: CfirClassLikeDeclaration): CfirClassLikeDeclaration? {
        val type = (ref as? CfirResolvedTypeRef)?.coneType
            ?: throw Cfir2ChirConversionException("unresolved hierarchy type", owner)
        if (type == ConeAnyType) return null
        if (type !is ConeClassLikeType) throw Cfir2ChirConversionException("unsupported hierarchy type", owner)
        val classId = type.classId
        if (classId in components.resolvingHierarchy) throw Cfir2ChirConversionException("cyclic external hierarchy: $classId", owner)
        storage.constructibleType(classId)?.let { existing ->
            if (type.isInterface != (existing is CfirInterface)) throw Cfir2ChirConversionException("hierarchy type kind mismatch: $classId", owner)
            return existing
        }
        val external = components.externalTypeResolver.resolve(type, owner.moduleData.session)
            ?: throw Cfir2ChirConversionException("superclass or interface dependency declaration is unavailable: $classId", owner)
        if (external.symbol.classId != classId || external !is CfirClass && external !is CfirInterface ||
            type.isInterface != (external is CfirInterface)) {
            throw Cfir2ChirConversionException("external hierarchy declaration identity or kind mismatch: $classId", owner)
        }
        components.resolvingHierarchy += classId
        try {
            storage.registerConstructibleType(external)
            val ownerId = components.declarationId(external.symbol)
            val edges = external.superTypeRefs.filter { (it as? CfirResolvedTypeRef)?.coneType != ConeAnyType }
            val (interfaces, concrete) = edges.partition(typeMapper::isInterfaceHierarchyType)
            if (concrete.size > 1 || external is CfirInterface && concrete.isNotEmpty()) {
                throw Cfir2ChirConversionException("invalid external hierarchy: $classId", external)
            }
            val parent = concrete.singleOrNull()?.let { resolveHierarchyEdge(it, external) as? CfirClass
                ?: throw Cfir2ChirConversionException("invalid external superclass: $classId", external) }
            interfaces.forEach { resolveHierarchyEdge(it, external) }
            var constructorIndex = 0
            fun importFunction(function: CfirFunction): DefaultChirFunctionDeclaration {
                val constructor = function is CfirConstructor
                registerFunctionHeader(function, external.symbol,
                    constructorId = if (constructor) Cfir2ChirIds.generatedId("constructor", ownerId, constructorIndex++) else null,
                    constructedTypeId = if (constructor) ownerId else null)
                val header = storage.getFunctionHeader(function.symbol)
                val declaration = DefaultChirFunctionDeclaration(
                    semanticId = header.semanticId, name = header.name, returnType = header.returnType,
                    parameters = header.abiParameters, blocks = emptyList(), entryBlockId = null,
                    attributes = if (header.isAbstract) setOf(ChirBooleanAttribute("abstract", true)) else emptySet(),
                    constructedTypeId = header.constructedTypeId, hasBody = false, isImported = true,
                    genericTypeParameters = header.genericTypeParameters, isStatic = header.isStatic,
                )
                storage.registerFunction(function.symbol, declaration)
                return declaration
            }
            val members = buildList<ChirDeclaration> {
                external.declarations.forEach { member ->
                    when (member) {
                        is CfirFieldVariable -> {
                            registerVariableHeader(member, ownerId)
                            add(storage.getVariableOrNull(member.symbol)!!.declaration)
                        }
                        is CfirConstructor -> if (!member.status.isStatic) add(importFunction(member)) else Unit
                        is CfirFunction -> add(importFunction(member))
                        is CfirProperty -> {
                            member.getter?.let { add(importFunction(it)) }
                            member.setter?.let { add(importFunction(it)) }
                        }
                        else -> Unit // Nested declarations are imported independently when referenced.
                    }
                }
            }
            components.importedHierarchy[classId] = DefaultChirClassDeclaration(
                semanticId = ownerId, name = external.name.asString(), typeDeclarationId = classId.toChirTypeDeclarationId(),
                typeParameters = external.typeParameters.map { it.name.asString() },
                typeParameterTypes = typeMapper.mapTypeParameters(external.typeParameters),
                superTypes = concrete.map(typeMapper::mapHierarchyTypeRef),
                implementedTypes = interfaces.map(typeMapper::mapHierarchyTypeRef),
                directSuperclassId = parent?.let { components.declarationId(it.symbol) },
                memberDeclarations = members,
                isInterface = external is CfirInterface,
            )
            return external
        } finally {
            components.resolvingHierarchy.remove(classId)
        }
    }

    /** Lower ordinary functions. Constructors require an explicit owning type. */
    private fun convertFunction(function: CfirFunction): DefaultChirFunctionDeclaration {
        if (function is CfirConstructor) {
            throw Cfir2ChirConversionException("constructor has no constructible CHIR owner", function)
        }
        val header = storage.getFunctionHeader(function.symbol)
        val declaration =
            Cfir2ChirFunctionBodyConverter(
                components = components,
                packageName = packageName,
                function = function,
                header = header,
            ).convert()
        storage.registerFunction(function.symbol, declaration)
        return declaration
    }

    /**
     * 将 CFIR code fragment 转换为合成 CHIR 函数声明。
     */
    private fun convertCodeFragment(codeFragment: CfirCodeFragment): DefaultChirFunctionDeclaration {
        val returnType = codeFragment.block.coneTypeOrNull?.let(typeMapper::mapConeTypeRef)
            ?: throw Cfir2ChirConversionException("code fragment block must carry resolved Cone type before CHIR lowering", codeFragment.block)
        val header = ChirFunctionHeader(
            semanticId = components.declarationId(codeFragment.symbol),
            name = "<code-fragment>",
            returnType = returnType,
            parameters = emptyList(),
        )
        return Cfir2ChirFunctionBodyConverter(
            components = components,
            packageName = packageName,
            header = header,
            body = codeFragment.block,
            bodySource = codeFragment,
        ).convert().copy(
            attributes = setOf(ChirStringAttribute("cfir.kind", "codeFragment")),
        )
    }

    /**
     * 为不同 CFIR 函数形态生成 CHIR 函数名。
     */
    private fun CfirFunction.nameForChir(): String =
        when (this) {
            is org.cangnova.cangjie.cfir.declarations.CfirNamedFunction -> {
                name.asString()
            }

            is org.cangnova.cangjie.cfir.declarations.CfirMainFunction -> {
                "main"
            }

            is CfirMacroDeclaration -> {
                name.asString()
            }

            is CfirFinalizer -> {
                "finalize"
            }

            is CfirConstructor -> {
                symbol.name.asString()
            }

            is CfirPropertyAccessor -> {
                val accessorName = if (isGetter) "get" else "set"
                "$accessorName:${propertySymbol.callableId.callableName.asString()}"
            }

            is org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction -> {
                "anonymous"
            }

            else -> {
                symbol.name.asString()
            }
        }

    /**
     * Header registration must not execute or evaluate an initializer. Definitions
     * preserve the already resolved constant, while executable initialization is
     * explicitly rejected until the corresponding lowering is implemented.
     */
    private fun convertVariableDefinition(
        variable: CfirVariable,
        topLevel: Boolean,
    ): DefaultChirVariableDeclaration {
        val declaration = (storage.getVariableOrNull(variable.symbol)?.declaration as? DefaultChirVariableDeclaration)
            ?: variable.toChirVariableDeclaration()
        val expression = variable.initializer ?: return declaration
        val packageGlobal = topLevel && !variable.isLocal && variable.symbol.callableId.classId == null
        if (!packageGlobal && declaration.staticOwnerId == null) {
            throw Cfir2ChirConversionException(
                "member or local initializer requires its own storage and constructor lowering",
                expression,
            )
        }
        val converter = Cfir2ChirConstantConverter(typeMapper)
        val initializer =
            when (expression) {
                is CfirLiteralExpression -> converter.literal(expression)
                is CfirConstantValueExpression -> converter.evaluated(expression.constantValue, expression)
                else -> return declaration
            } ?: throw Cfir2ChirConversionException("initializer requires a materializable value", expression)
        if (initializer.type != declaration.type) {
            throw Cfir2ChirConversionException(
                "initializer type differs from resolved declaration type",
                expression,
            )
        }
        return declaration.copy(initializer = initializer)
    }

    /**
     * 将 CFIR 变量声明转换为 CHIR 变量声明。
     */
    private fun CfirVariable.toChirVariableDeclaration(): DefaultChirVariableDeclaration =
        DefaultChirVariableDeclaration(
            semanticId = components.declarationId(symbol),
            name = when (this) {
                is CfirFieldVariable -> name.asString()
                is org.cangnova.cangjie.cfir.declarations.CfirResourceVariable -> name.asString()
                is org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable -> name.asString()
                is org.cangnova.cangjie.cfir.declarations.CfirPatternVariable -> pattern::class.simpleName ?: "<pattern>"
                is CfirValueParameter -> symbol.name.asString()
            },
            type = typeMapper.mapTypeRef(returnTypeRef),
            mutable = isVar,
        )

    /**
     * 将 CFIR property 转换为 CHIR property 声明。
     */
    private fun CfirProperty.toChirPropertyDeclaration(): DefaultChirPropertyDeclaration =
        DefaultChirPropertyDeclaration(
            semanticId = components.declarationId(symbol),
            name = name.asString(),
            type = typeMapper.mapTypeRef(returnTypeRef),
            mutable = setter != null,
        )

    /**
     * 将 enum constructor 转换为返回 enum case 值的 CHIR 函数。
     *
     * 无 payload 的 case：函数体发射 `jvm.getstatic`（owner 为枚举类
     * internal name、name 为 case 名），与后端 enum `<clinit>` 实例化的
     * 静态常量字段对齐，`cfir.enum_constructor` 占位被消化。
     * 带 payload 的 case：构造需要枚举 payload ABI（后端 `<clinit>` 尚
     * 只实例化无参 case），保留占位。
     */
    private fun convertEnumConstructor(constructor: CfirEnumConstructor): DefaultChirFunctionDeclaration {
        val header = storage.getFunctionHeader(constructor.symbol)
        val expressionId = Cfir2ChirIds.generatedId("enum_ctor", header.semanticId, 0)
        val resultValue =
            ChirLocalValue(
                semanticId = expressionId,
                type = header.returnType,
                name = expressionId.value,
            )
        val caseExpression =
            enumCaseExpressionOrNull(constructor, header, expressionId)
                ?: ChirOtherExpression(
                    semanticId = expressionId,
                    operation = Cfir2ChirOperation.CFIR_ENUM_CONSTRUCTOR.canonicalName,
                    operands =
                        header.parameters.map { parameter ->
                            org.cangnova.cangjie.chir.core.value.ChirParameterValue(
                                semanticId = parameter.semanticId,
                                type = parameter.type,
                                name = parameter.name,
                                ownerFunctionId = header.semanticId,
                            )
                        },
                    resultType = header.returnType,
                    attributes = setOf(ChirStringAttribute("cfir.enumConstructor", constructor.name.asString())),
                )
        return DefaultChirFunctionDeclaration(
            semanticId = header.semanticId,
            name = header.name,
            returnType = header.returnType,
            parameters = header.parameters,
            blocks =
                listOf(
                    ChirBlock(
                        semanticId = Cfir2ChirIds.generatedId("entry", header.semanticId, 1),
                        name = "entry",
                        expressions = listOf(caseExpression),
                        terminator =
                            ChirReturnTerminator(
                                semanticId = Cfir2ChirIds.generatedId("return", header.semanticId, 2),
                                returnValue = resultValue,
                            ),
                    ),
                ),
            entryBlockId = Cfir2ChirIds.generatedId("entry", header.semanticId, 1),
            attributes = setOf(ChirStringAttribute("cfir.kind", "enumConstructor")),
        )
    }

    /**
     * 为无 payload 的 enum case 构造 `jvm.getstatic` 表达式。
     *
     * 返回类型必须是点分名称的 `ChirEnumType` 才能推导 owner；
     * 否则返回 null 由调用方回退占位。
     */
    private fun enumCaseExpressionOrNull(
        constructor: CfirEnumConstructor,
        header: ChirFunctionHeader,
        expressionId: org.cangnova.cangjie.chir.core.identity.ChirSemanticId,
    ): ChirOtherExpression? {
        if (header.parameters.isNotEmpty()) return null
        val enumType =
            (header.returnType as? org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef)?.type
                as? org.cangnova.cangjie.chir.core.type.ChirEnumType ?: return null
        if (!enumType.name.contains('.')) return null
        val ownerInternalName = enumType.name.replace('.', '/')
        return ChirOtherExpression(
            semanticId = expressionId,
            operation = "jvm.getstatic",
            operands = emptyList(),
            resultType = header.returnType,
            attributes =
                setOf(
                    ChirStringAttribute("jvm.owner", ownerInternalName),
                    ChirStringAttribute("jvm.name", constructor.name.asString()),
                ),
        )
    }

    /**
     * 将 CFIR 类型引用渲染为声明属性中可读的类型名称。
     */
    private fun org.cangnova.cangjie.cfir.types.CfirTypeRef.renderNameForDeclaration(): String = typeMapper.mapTypeRef(this).renderName
}
