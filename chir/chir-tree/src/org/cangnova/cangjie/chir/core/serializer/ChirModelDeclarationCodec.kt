package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.ModelAttribute
import PackageFormat.ModelAttributeKind
import PackageFormat.ModelDeclaration
import PackageFormat.ModelDeclarationKind
import PackageFormat.ModelModule
import PackageFormat.ModelPackageLayout
import com.google.flatbuffers.FlatBufferBuilder
import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirCustomTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirInterfaceDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirPropertyDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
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
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant

/** Declaration ownership is independent of the executable value table. */
@OptIn(ExperimentalUnsignedTypes::class)
internal object ChirModelDeclarationCodec {
    private data class Shape(
        val kind: UByte,
        val type: ChirTypeRef? = null,
        val mutable: Boolean = false,
        val initializer: ChirTypedConstant? = null,
        val typeParameters: List<String> = emptyList(),
        val members: List<ChirDeclaration> = emptyList(),
        val fields: List<ChirVariableDeclaration> = emptyList(),
        val parameters: List<ChirVariableDeclaration> = emptyList(),
        val supers: List<ChirTypeRef> = emptyList(),
        val implementations: List<ChirTypeRef> = emptyList(),
        val cases: List<String> = emptyList(),
        val entry: ChirSemanticId? = null,
        val constructedType: ChirSemanticId? = null,
        val directSuperclass: ChirSemanticId? = null,
        val staticOwner: ChirSemanticId? = null,
    )

    private fun shape(d: ChirDeclaration): Shape =
        when (d) {
            is ChirFunctionDeclaration -> {
                Shape(
                    ModelDeclarationKind.FUNCTION,
                    type = d.returnType,
                    parameters = d.parameters,
                    entry = d.entryBlockId,
                    constructedType = d.constructedTypeId,
                )
            }

            is ChirVariableDeclaration -> {
                Shape(
                    if (d is ChirPropertyDeclaration) ModelDeclarationKind.PROPERTY else ModelDeclarationKind.VARIABLE,
                    d.type,
                    d.mutable,
                    d.initializer,
                    staticOwner = d.staticOwnerId,
                )
            }

            is ChirClassDeclaration -> {
                Shape(
                    ModelDeclarationKind.CLASS,
                    type = ChirResolvedTypeRef(ChirClassType(d.typeDeclarationId, typeArguments = d.typeParameterTypes)),
                    typeParameters = d.typeParameters,
                    members = d.memberDeclarations,
                    supers = d.superTypes,
                    implementations = d.implementedTypes,
                    directSuperclass = d.directSuperclassId,
                )
            }

            is ChirInterfaceDeclaration -> {
                Shape(
                    ModelDeclarationKind.INTERFACE,
                    typeParameters = d.typeParameters,
                    members = d.memberDeclarations,
                    supers = d.superInterfaceTypes,
                )
            }

            is ChirStructDeclaration -> {
                Shape(
                    ModelDeclarationKind.STRUCT,
                    type = ChirResolvedTypeRef(ChirStructType(d.typeDeclarationId, typeArguments = d.typeParameterTypes)),
                    typeParameters = d.typeParameters,
                    members = d.memberDeclarations,
                    fields = d.fieldDeclarations,
                )
            }

            is ChirEnumDeclaration -> {
                Shape(
                    ModelDeclarationKind.ENUM,
                    type = ChirResolvedTypeRef(ChirEnumType(d.typeDeclarationId, d.caseTypes, d.typeParameterTypes)),
                    typeParameters = d.typeParameters,
                    members = d.memberDeclarations,
                    cases = d.cases,
                )
            }

            is ChirExtendDeclaration -> {
                Shape(
                    ModelDeclarationKind.EXTEND,
                    type = d.targetType,
                    typeParameters = d.typeParameters,
                    members = d.memberDeclarations,
                    implementations = d.extendedTypes,
                )
            }

            is ChirTypeDeclaration -> {
                if (d is ChirCustomTypeDeclaration) fail("unsupported custom type declaration")
                Shape(ModelDeclarationKind.TYPE, typeParameters = d.typeParameters)
            }
        }

    class Pool(
        private val pkg: ChirPackage,
        private val typeIdOf: (ChirTypeRef) -> UInt,
        private val constants: ChirModelConstantCodec.Pool,
    ) {
        private val declarations = mutableListOf<ChirDeclaration>()
        private val ids = linkedMapOf<ChirSemanticId, UInt>()
        private val visiting = hashSetOf<ChirSemanticId>()

        init {
            if (pkg.modules
                    .map { it.semanticId }
                    .distinct()
                    .size != pkg.modules.size
            ) {
                fail("duplicate module id")
            }
            if (pkg.members.importedVariables.any { it.initializer != null }) fail("imported initializer")
            roots(pkg).forEach { register(it, 0) }
        }

        val functions: List<ChirFunctionDeclaration> get() = declarations.filterIsInstance<ChirFunctionDeclaration>()

        private fun register(
            d: ChirDeclaration,
            depth: Int,
        ) {
            if (depth > 64 || !visiting.add(d.semanticId)) fail("cyclic or excessively nested declaration")
            try {
                ids[d.semanticId]?.let {
                    if (declarations[it.toInt() - 1] != d) fail("conflicting declaration identity ${d.semanticId}")
                    return
                }
                val r = shape(d)
                (r.members + r.fields + r.parameters).forEach { register(it, depth + 1) }
                (listOfNotNull(r.type) + r.supers + r.implementations).forEach { typeIdOf(it) }
                r.initializer?.let {
                    if (it.type != r.type) fail("initializer type mismatch")
                    constants.register(it)
                }
                if (d is ChirFunctionDeclaration && d.parameters.any { it.initializer != null }) fail("static parameter initializer")
                if (d.attributes.any { it.key == "initializer" }) fail("string initializer is not supported by the new schema")
                if (declarations.size >= 1_000_000) fail("too many declarations")
                declarations += d
                ids[d.semanticId] = declarations.size.toUInt()
            } finally {
                visiting.remove(d.semanticId)
            }
        }

        private fun refs(values: List<ChirDeclaration>) =
            values
                .map {
                    ids[it.semanticId] ?: fail("unknown declaration ${it.semanticId}")
                }.toUIntArray()

        fun encode(b: FlatBufferBuilder): Int {
            val records =
                declarations
                    .mapIndexed { index, d ->
                        val r = shape(d)
                        ModelDeclaration.createModelDeclaration(
                            b,
                            (index + 1).toUInt(),
                            r.kind,
                            b.createString(d.semanticId.value),
                            b.createString(d.name),
                            ModelDeclaration.createAttributesVector(b, encodeAttributes(b, d.attributes)),
                            r.type?.let(typeIdOf) ?: 0u,
                            r.mutable,
                            r.initializer?.let(constants::idOf) ?: 0u,
                            ModelDeclaration.createTypeParametersVector(b, r.typeParameters.map(b::createString).toIntArray()),
                            ModelDeclaration.createMembersVector(b, refs(r.members)),
                            ModelDeclaration.createFieldsVector(b, refs(r.fields)),
                            ModelDeclaration.createParametersVector(b, refs(r.parameters)),
                            ModelDeclaration.createSuperTypesVector(b, r.supers.map(typeIdOf).toUIntArray()),
                            ModelDeclaration.createImplementedTypesVector(b, r.implementations.map(typeIdOf).toUIntArray()),
                            ModelDeclaration.createCasesVector(b, r.cases.map(b::createString).toIntArray()),
                            r.entry?.value?.let(b::createString) ?: 0,
                            r.constructedType?.value?.let(b::createString) ?: 0,
                            r.directSuperclass?.value?.let(b::createString) ?: 0,
                            r.staticOwner?.value?.let(b::createString) ?: 0,
                        )
                    }.toIntArray()
            val modules =
                pkg.modules
                    .map {
                        ModelModule.createModelModule(
                            b,
                            b.createString(it.semanticId.value),
                            b.createString(it.name),
                            ModelModule.createDeclarationsVector(b, refs(it.declarations)),
                        )
                    }.toIntArray()
            return ModelPackageLayout.createModelPackageLayout(
                b,
                ModelPackageLayout.createDeclarationsVector(b, records),
                ModelPackageLayout.createModulesVector(b, modules),
                ModelPackageLayout.createGlobalVariablesVector(b, refs(pkg.members.globalVariables)),
                ModelPackageLayout.createGlobalFunctionsVector(b, refs(pkg.members.globalFunctions)),
                ModelPackageLayout.createImportedVariablesVector(b, refs(pkg.members.importedVariables)),
                ModelPackageLayout.createImportedFunctionsVector(b, refs(pkg.members.importedFunctions)),
                ModelPackageLayout.createTypeDefinitionsVector(b, refs(pkg.typeDefinitions)),
                ModelPackageLayout.createImportedTypeDefinitionsVector(b, refs(pkg.importedTypeDefinitions)),
            )
        }
    }

    data class Layout(
        val modules: List<ChirModule>,
        val members: ChirPackageMembers,
        val typeDefinitions: List<ChirTypeDeclaration>,
        val importedTypeDefinitions: List<ChirTypeDeclaration>,
    )

    fun decode(
        layout: ModelPackageLayout,
        types: Map<UInt, ChirTypeRef>,
        constants: Map<UInt, ChirTypedConstant>,
        bodies: Map<ChirSemanticId, List<ChirBlock>>,
    ): Layout {
        val declarations = linkedMapOf<UInt, ChirDeclaration>()
        val symbols = hashSetOf<ChirSemanticId>()
        val usedBodies = hashSetOf<ChirSemanticId>()
        val depths = mutableMapOf<UInt, Int>()

        fun decl(id: UInt): ChirDeclaration = declarations[id] ?: fail("unknown or forward declaration reference $id")

        fun type(id: UInt): ChirTypeRef = types[id] ?: fail("unknown declaration type $id")

        fun decls(
            n: Int,
            get: (Int) -> UInt,
        ) = List(count(n)) { decl(get(it)) }

        fun refs(
            n: Int,
            get: (Int) -> UInt,
        ) = List(count(n)) { get(it) }

        fun names(
            n: Int,
            get: (Int) -> String?,
        ) = List(count(n)) { get(it) ?: fail("missing name") }

        fun typeRefs(
            n: Int,
            get: (Int) -> UInt,
        ) = List(count(n)) { type(get(it)) }
        for (index in 0 until count(layout.declarationsLength)) {
            val r = layout.declarations(index) ?: fail("missing declaration")
            if (r.declarationId != (index + 1).toUInt()) fail("invalid declaration id")
            val id = semantic(r.semanticId)
            if (!symbols.add(id)) fail("duplicate declaration semantic id $id")
            val name = r.name ?: fail("missing declaration name")
            val attributes = decodeAttributes(r.attributesLength, r::attributes)
            if (attributes.any { it.key == "initializer" }) fail("string initializer is not supported")
            val childIds = refs(r.membersLength, r::members) + refs(r.fieldsLength, r::fields) + refs(r.parametersLength, r::parameters)
            val depth = 1 + (childIds.maxOfOrNull { depths[it] ?: fail("invalid declaration dependency") } ?: -1)
            if (depth > 64) fail("declaration nesting exceeds limit")
            val s =
                Shape(
                    r.kind,
                    r.typeId.takeIf { it != 0u }?.let(::type),
                    r.mutable,
                    r.initializer.takeIf { it != 0u }?.let { constants[it] ?: fail("unknown initializer") },
                    names(r.typeParametersLength, r::typeParameters),
                    decls(r.membersLength, r::members),
                    requireKind<ChirVariableDeclaration>(decls(r.fieldsLength, r::fields)),
                    requireKind<ChirVariableDeclaration>(decls(r.parametersLength, r::parameters)),
                    typeRefs(r.superTypesLength, r::superTypes),
                    typeRefs(r.implementedTypesLength, r::implementedTypes),
                    names(r.casesLength, r::cases),
                    r.entryBlock?.let(::semantic),
                    r.constructedType?.let(::semantic),
                    r.directSuperclass?.let(::semantic),
                    r.staticOwner?.let(::semantic),
                )

            fun requiredType() = s.type ?: fail("missing declaration type")
            if (s.initializer != null && s.initializer.type != s.type) fail("initializer type mismatch")
            if (s.staticOwner != null && s.kind != ModelDeclarationKind.VARIABLE) fail("static owner is only valid for field storage")
            val declaration: ChirDeclaration =
                when (s.kind) {
                    ModelDeclarationKind.VARIABLE -> {
                        DefaultChirVariableDeclaration(id, name, requiredType(), s.mutable, attributes, s.initializer, s.staticOwner)
                    }

                    ModelDeclarationKind.PROPERTY -> {
                        DefaultChirPropertyDeclaration(id, name, requiredType(), s.mutable, attributes, s.initializer)
                    }

                    ModelDeclarationKind.FUNCTION -> {
                        if (s.parameters.any { it.initializer != null }) fail("static parameter initializer")
                        val entry = s.entry
                        val blocks = bodies[id] ?: emptyList()
                        if (id in bodies) usedBodies.add(id)
                        if (blocks.isNotEmpty() && blocks.none { it.semanticId == entry }) fail("unknown function entry block")
                        DefaultChirFunctionDeclaration(id, name, requiredType(), s.parameters, blocks, entry, attributes, s.constructedType, hasBody = entry != null)
                    }

                    ModelDeclarationKind.TYPE -> {
                        DefaultChirTypeDeclaration(id, name, s.typeParameters, attributes)
                    }

                    ModelDeclarationKind.CLASS -> {
                        val nominal = (requiredType() as? ChirResolvedTypeRef)?.type as? ChirClassType ?: fail("missing class identity")
                        DefaultChirClassDeclaration(id, name, nominal.declarationId, s.typeParameters, s.supers, s.implementations, s.members, attributes, s.directSuperclass, typeParameterTypes = nominal.typeArguments)
                    }

                    ModelDeclarationKind.INTERFACE -> {
                        DefaultChirInterfaceDeclaration(id, name, s.typeParameters, s.supers, s.members, attributes)
                    }

                    ModelDeclarationKind.STRUCT -> {
                        val nominal = (requiredType() as? ChirResolvedTypeRef)?.type as? ChirStructType ?: fail("missing struct identity")
                        DefaultChirStructDeclaration(id, name, nominal.declarationId, s.typeParameters, s.fields, s.members, attributes, typeParameterTypes = nominal.typeArguments)
                    }

                    ModelDeclarationKind.ENUM -> {
                        val nominal = (requiredType() as? ChirResolvedTypeRef)?.type as? ChirEnumType ?: fail("missing enum identity")
                        DefaultChirEnumDeclaration(id, name, nominal.declarationId, s.typeParameters, s.cases, s.members, attributes, typeParameterTypes = nominal.typeArguments, caseTypes = nominal.cases)
                    }

                    ModelDeclarationKind.EXTEND -> {
                        DefaultChirExtendDeclaration(id, name, requiredType(), s.implementations, s.typeParameters, s.members, attributes)
                    }

                    else -> {
                        fail("unknown declaration kind")
                    }
                }
            if (shape(declaration) != s) fail("invalid declaration metadata for $id")
            declarations[r.declarationId] = declaration
            depths[r.declarationId] = depth
        }
        if (usedBodies != bodies.keys) fail("unowned executable function body")
        val modules =
            List(count(layout.modulesLength)) {
                val m = layout.modules(it) ?: fail("missing module")
                ChirModule(semantic(m.semanticId), m.name ?: fail("missing module name"), decls(m.declarationsLength, m::declarations))
            }
        if (modules.map { it.semanticId }.distinct().size != modules.size) fail("duplicate module id")
        val members =
            ChirPackageMembers(
                requireKind(decls(layout.globalVariablesLength, layout::globalVariables)),
                requireKind(decls(layout.globalFunctionsLength, layout::globalFunctions)),
                requireKind(decls(layout.importedVariablesLength, layout::importedVariables)),
                requireKind(decls(layout.importedFunctionsLength, layout::importedFunctions)),
            )
        if (members.importedVariables.any { it.initializer != null }) fail("imported initializer")
        return Layout(
            modules,
            members,
            requireKind(decls(layout.typeDefinitionsLength, layout::typeDefinitions)),
            requireKind(decls(layout.importedTypeDefinitionsLength, layout::importedTypeDefinitions)),
        )
    }

    private fun roots(pkg: ChirPackage): List<ChirDeclaration> =
        pkg.members.globalVariables + pkg.members.globalFunctions + pkg.members.importedVariables + pkg.members.importedFunctions +
            pkg.typeDefinitions + pkg.importedTypeDefinitions + pkg.modules.flatMap { it.declarations }

    private inline fun <reified T : ChirDeclaration> requireKind(values: List<ChirDeclaration>): List<T> =
        values.map { it as? T ?: fail("incorrect declaration reference kind") }

    internal fun encodeAttributes(
        b: FlatBufferBuilder,
        values: Set<ChirAttribute>,
    ): IntArray =
        values
            .map {
                when (it) {
                    is ChirBooleanAttribute -> {
                        ModelAttribute.createModelAttribute(
                            b,
                            b.createString(it.key),
                            ModelAttributeKind.BOOL,
                            it.enabled,
                            0,
                        )
                    }

                    is ChirStringAttribute -> {
                        ModelAttribute.createModelAttribute(
                            b,
                            b.createString(it.key),
                            ModelAttributeKind.STRING,
                            false,
                            b.createString(it.value),
                        )
                    }
                }
            }.toIntArray()

    internal fun decodeAttributes(
        n: Int,
        get: (Int) -> ModelAttribute?,
    ): Set<ChirAttribute> {
        val attributes =
            List(count(n)) {
                val a = get(it) ?: fail("missing declaration attribute")
                val key = a.key ?: fail("missing attribute key")
                when (a.kind) {
                    ModelAttributeKind.BOOL -> {
                        if (a.text != null) fail("invalid boolean attribute")
                        ChirBooleanAttribute(key, a.enabled)
                    }

                    ModelAttributeKind.STRING -> {
                        if (a.enabled) fail("invalid string attribute")
                        ChirStringAttribute(key, a.text ?: fail("missing attribute value"))
                    }

                    else -> {
                        fail("unknown declaration attribute kind")
                    }
                }
            }
        if (attributes.distinct().size != attributes.size) fail("duplicate declaration attribute")
        return attributes.toSet()
    }

    private fun semantic(text: String?): ChirSemanticId = ChirSemanticId(text?.takeIf { it.isNotBlank() } ?: fail("missing semantic id"))

    private fun count(n: Int): Int = n.also { if (it !in 0..1_000_000) fail("invalid declaration vector length") }

    private fun fail(message: String): Nothing = throw ChirSerializationException(message)
}
