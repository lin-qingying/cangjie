package org.cangnova.cangjie.chir.core.serializer

/** 官方 Stdx CHIR 中 uint32 ID 字段的引用域语义。 */
internal object OfficialStdxChirReferenceSemantics {
    private val fieldsByTable: Map<String, Map<String, OfficialStdxChirTableDomain>> = buildMap {
        fun add(domain: OfficialStdxChirTableDomain, table: String, vararg fields: String) {
            put(table, get(table).orEmpty() + fields.associateWith { domain })
        }

        add(OfficialStdxChirTableDomain.TYPE, "Type", "argTys")
        add(OfficialStdxChirTableDomain.DEFINITION, "CustomType", "customTypeDef")
        add(OfficialStdxChirTableDomain.TYPE, "GenericType", "upperBounds")
        add(OfficialStdxChirTableDomain.VALUE, "WrappedRawMethod", "rawMethod")
        add(OfficialStdxChirTableDomain.TYPE, "OverrideSrcFuncType", "type")
        add(OfficialStdxChirTableDomain.TYPE, "Value", "type")
        add(OfficialStdxChirTableDomain.VALUE, "Parameter", "ownedFunc", "paramDftValFunc")
        add(OfficialStdxChirTableDomain.EXPRESSION, "Parameter", "ownedLambda")
        add(OfficialStdxChirTableDomain.EXPRESSION, "LocalVar", "associatedExpr")
        add(OfficialStdxChirTableDomain.DEFINITION, "GlobalValue", "declaredParent")
        add(OfficialStdxChirTableDomain.VALUE, "GlobalVar", "initializer")
        add(OfficialStdxChirTableDomain.VALUE, "Function", "genericDecl", "paramDftValHostParam", "body", "params", "retVal")
        add(OfficialStdxChirTableDomain.TYPE, "Function", "genericTypeParams")
        add(OfficialStdxChirTableDomain.VALUE, "Block", "parentGroup", "predecessors")
        add(OfficialStdxChirTableDomain.EXPRESSION, "Block", "exprs")
        add(OfficialStdxChirTableDomain.TYPE, "Block", "exceptionCatchList")
        add(OfficialStdxChirTableDomain.VALUE, "BlockGroup", "entryBlock", "blocks", "ownedFunc")
        add(OfficialStdxChirTableDomain.EXPRESSION, "BlockGroup", "ownedExpression")
        add(OfficialStdxChirTableDomain.TYPE, "MemberVarInfo", "type")
        add(OfficialStdxChirTableDomain.VALUE, "MemberVarInfo", "initializerFunc")
        add(OfficialStdxChirTableDomain.DEFINITION, "MemberVarInfo", "outerDef")
        add(
            OfficialStdxChirTableDomain.TYPE,
            "VirtualMethodInfo",
            "sigType",
            "methodGenericTypeParams",
            "originalType",
            "parentType",
            "returnType",
        )
        add(OfficialStdxChirTableDomain.VALUE, "VirtualMethodInfo", "instance")
        add(OfficialStdxChirTableDomain.TYPE, "VTableInType", "srcParentType")
        add(OfficialStdxChirTableDomain.TYPE, "CustomTypeDef", "type", "implementedInterfaces")
        add(OfficialStdxChirTableDomain.DEFINITION, "CustomTypeDef", "genericDecl")
        add(OfficialStdxChirTableDomain.VALUE, "CustomTypeDef", "methods", "staticMemberVars", "instanceVarInitFunc")
        add(OfficialStdxChirTableDomain.TYPE, "EnumCtorInfo", "funcType")
        add(OfficialStdxChirTableDomain.TYPE, "ExtendDef", "extendedType", "genericParams")
        add(OfficialStdxChirTableDomain.VALUE, "ClassDef", "annotationTargets")
        add(OfficialStdxChirTableDomain.TYPE, "ClassDef", "superClass")
        add(
            OfficialStdxChirTableDomain.VALUE,
            "Expression",
            "operands",
            "blockGroups",
            "owner",
            "resultLocalVar",
        )
        add(OfficialStdxChirTableDomain.TYPE, "Expression", "resultTy")
        add(OfficialStdxChirTableDomain.TYPE, "AllocateBase", "allocatedType")
        add(OfficialStdxChirTableDomain.TYPE, "FuncCall", "instantiatedTypeArgs", "objType")
        add(OfficialStdxChirTableDomain.TYPE, "FuncSigInfo", "funcType", "genericTypeParams")
        add(OfficialStdxChirTableDomain.TYPE, "InstanceOf", "targetType")
        add(OfficialStdxChirTableDomain.TYPE, "RawArrayAllocateBase", "elementType")
        add(OfficialStdxChirTableDomain.VALUE, "SpawnBase", "executeClosure")
        add(OfficialStdxChirTableDomain.TYPE, "Lambda", "funcTy", "genericTypeParams")
        add(OfficialStdxChirTableDomain.VALUE, "Lambda", "params", "body", "retVal", "paramDftValHostParam")
        add(OfficialStdxChirTableDomain.EXPRESSION, "Lambda", "genericDecl")
        add(OfficialStdxChirTableDomain.TYPE, "GetInstantiateValue", "instantiateTypes")
        add(OfficialStdxChirTableDomain.TYPE, "GetRTTIStatic", "rttiType")
        add(OfficialStdxChirTableDomain.VALUE, "CHIRPackage", "packageInitFunc", "packageLiteralInitFunc")
    }

    /** Vector position is the ID for TYPE, VALUE and EXPRESSION; only DEFINITION stores a typed identity. */
    private val identityFields = mapOf(
        OfficialStdxChirTableDomain.DEFINITION to ("CustomTypeDef" to "customTypeDefId"),
    )

    fun referenceDomain(schemaType: String, fieldName: String): OfficialStdxChirTableDomain? =
        fieldsByTable[schemaType]?.get(fieldName)

    fun identityField(domain: OfficialStdxChirTableDomain): Pair<String, String>? = identityFields[domain]

    fun documentedFields(): Map<Pair<String, String>, OfficialStdxChirTableDomain> =
        fieldsByTable.flatMap { (table, fields) -> fields.map { (field, domain) -> (table to field) to domain } }
            .toMap() + ("CustomTypeDef" to "customTypeDefID" to OfficialStdxChirTableDomain.DEFINITION)
}
