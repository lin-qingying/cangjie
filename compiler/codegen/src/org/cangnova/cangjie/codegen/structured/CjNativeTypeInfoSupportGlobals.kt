package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.PlanConstant
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanGlobal
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalAttribute
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalLinkage
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalVisibility
import org.cangnova.cangjie.llvm.api.plan.PlanMetadataAttachment
import org.cangnova.cangjie.llvm.api.plan.PlanMetadataTableBuilder
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative

/** SDK 1.2.1 Linux x64 原生 IR 确认的 TypeInfo 字段顺序。 */
internal enum class CjNative64TypeInfoField {
    NAME,
    KIND,
    FLAGS,
    FIELD_COUNT,
    INSTANCE_SIZE,
    GC_TIB,
    UUID,
    ALIGNMENT,
    TYPE_ARGUMENT_COUNT,
    INHERIT_COUNT,
    FIELD_OFFSETS,
    SOURCE_GENERIC_OR_FINALIZER,
    TYPE_ARGUMENTS,
    FIELD_TYPES,
    SUPER_TYPE,
    EXTENSION_DEFINITIONS,
    METHOD_TABLE,
    REFLECTION,
}

/** TypeInfo 初始化所需的支撑常量及其在包级扩展表中的连续区间。 */
internal data class ClassTypeInfoSupport(
    val ownerId: ChirSemanticId,
    val typeInfoSymbol: String,
    val typeInfoGlobalIndex: Int,
    val namePointer: Int,
    val fieldOffsetsPointer: Int,
    val fieldTypesPointer: Int,
    val gcTibPointer: Int,
    val superTypePointer: Int,
    val extensionDefsPointer: Int,
    val extensionDefStartIndex: Int,
    val extensionDefCount: Int,
    /** 前端标志 0x8000 与继承记录数量合并，包含 Object 和当前类。 */
    val inheritedClassCount: UShort,
)

/** 以 CHIR 身份关联目标类，保留每条继承记录的原生符号和标志。 */
internal data class ClassExtensionDefSupport(
    val targetOwnerId: ChirSemanticId,
    val inheritedTypeName: String,
    val globalName: String,
    val globalIndex: Int,
    val flags: UByte,
)

internal data class ClassTypeInfoSupportPlan(
    val plan: LlvmModulePlan,
    val typeInfoType: PlanTypeId,
    val extensionDefType: PlanTypeId,
    val extensionDefsGlobalIndex: Int?,
    val classes: Map<ChirSemanticId, ClassTypeInfoSupport>,
    val extensionDefs: List<ClassExtensionDefSupport>,
)

/**
 * 按 SDK 1.2.1 ABI 生成非泛型具体类的 TypeInfo 支撑表和 ExtensionDef 继承记录。
 * 当前入口要求无接口和非构造成员方法，因此方法表为空是已核验的语义。
 * 需要虚表或接口表的声明必须由对应 lowering 处理，不能生成空表代替。
 */
internal object CjNative64TypeInfoSupportGlobals {
    private const val INHERITED_CLASS_NUM_FE_FLAG = 0x8000
    private const val MAX_INHERITED_CLASS_COUNT = 0x3fff

    private data class InheritedType(
        val runtimeName: String,
        val typeInfoGlobalIndex: Int,
    )

    private data class ExtensionRecord(
        val target: ClassTypeInfoCandidate,
        val inherited: InheritedType,
        val flags: UByte,
        val globalName: String,
    )

    fun build(
        metadata: ClassTypeInfoCandidateSet,
        moduleName: String,
        targetTriple: String,
        runtimeNames: Map<ChirSemanticId, String>,
        fieldTypeSymbols: Map<ChirTypeRef, String>,
        rootObjectTypeInfoSymbol: String = "std.core:Object.ti",
    ): ClassTypeInfoSupportPlan {
        require(targetTriple == "x86_64-unknown-linux-gnu") {
            "TypeInfo support emission currently requires the audited Linux x64 target"
        }
        require(runtimeNames.keys == metadata.candidates.keys) { "every class requires an explicit runtime type name" }
        require(runtimeNames.values.distinct().size == runtimeNames.size) { "duplicate runtime type name" }
        require(runtimeNames.values.all { it.isNotBlank() && it.none { c -> c.code == 0 } && !it.endsWith(".ti") }) {
            "invalid runtime type name"
        }
        require(rootObjectTypeInfoSymbol.endsWith(".ti") && rootObjectTypeInfoSymbol.none { it.code == 0 }) {
            "an explicit root Object TypeInfo symbol is required"
        }
        require(fieldTypeSymbols.values.all { it.isNotBlank() && it.none { c -> c.code == 0 } && it.endsWith(".ti") }) {
            "invalid TypeInfo symbol"
        }

        val ordered = metadata.candidates.values.sortedBy { it.ownerId.value }
        for (candidate in ordered) {
            if (candidate.declaration.typeParameters.isNotEmpty() || candidate.declaration.implementedTypes.isNotEmpty()) {
                throw CodegenLoweringException(
                    "ExtensionDef support requires a non-generic class without implemented interfaces",
                    candidate.ownerId,
                )
            }
            val methods =
                candidate.declaration.memberDeclarations
                    .filterIsInstance<ChirFunctionDeclaration>()
                    .filter { it.constructedTypeId != candidate.ownerId }
            if (methods.isNotEmpty()) {
                throw CodegenLoweringException(
                    "ExtensionDef support requires a class without non-constructor methods or virtual tables",
                    candidate.ownerId,
                )
            }
        }

        val types = mutableListOf<PlanType>()

        fun type(
            kind: PlanTypeKind,
            bits: Int = 0,
            name: String? = null,
            elements: List<PlanTypeId> = emptyList(),
            count: Int = 0,
            addressSpace: Int = 0,
        ): PlanTypeId {
            val existing =
                types.firstOrNull {
                    it.kind == kind && it.bitWidth == bits && it.name == name &&
                        it.elements == elements && it.arrayLength == count && it.addressSpace == addressSpace
                }
            if (existing != null) return existing.id
            val id = PlanTypeId(types.size)
            types += PlanType(id, kind, bits, name, elements, count, addressSpace)
            return id
        }

        val i8 = type(PlanTypeKind.INTEGER, 8)
        val i16 = type(PlanTypeKind.INTEGER, 16)
        val i32 = type(PlanTypeKind.INTEGER, 32)
        val ptr = type(PlanTypeKind.POINTER)
        val typeInfoFields =
            CjNative64TypeInfoField.entries.map {
                when (it) {
                    CjNative64TypeInfoField.KIND, CjNative64TypeInfoField.FLAGS,
                    CjNative64TypeInfoField.ALIGNMENT, CjNative64TypeInfoField.TYPE_ARGUMENT_COUNT,
                    -> i8

                    CjNative64TypeInfoField.FIELD_COUNT, CjNative64TypeInfoField.INHERIT_COUNT -> i16

                    CjNative64TypeInfoField.INSTANCE_SIZE, CjNative64TypeInfoField.UUID -> i32

                    else -> ptr
                }
            }
        val tiType = type(PlanTypeKind.STRUCT, name = "TypeInfo", elements = typeInfoFields)
        val extDefType =
            type(
                PlanTypeKind.STRUCT,
                name = "ExtensionDef",
                elements = listOf(i32, i8, i8, i16, ptr, ptr, ptr, ptr),
            )

        val payloadTypes = metadata.payloads.types.associateBy { it.id }
        val importedTypes = mutableMapOf<PlanTypeId, PlanTypeId>()

        fun importType(id: PlanTypeId): PlanTypeId =
            importedTypes.getOrPut(id) {
                val source = payloadTypes.getValue(id)
                type(
                    source.kind,
                    source.bitWidth,
                    source.name,
                    source.elements.map(::importType),
                    source.arrayLength,
                    source.addressSpace,
                )
            }

        val globals = mutableListOf<PlanGlobal>()
        val metadataTable = PlanMetadataTableBuilder()
        val constants = mutableListOf<PlanConstant>()
        val constantIndices = linkedMapOf<PlanConstant, Int>()
        val declarations = linkedMapOf<String, Int>()

        fun constant(value: PlanConstant): Int =
            constantIndices.getOrPut(value) {
                constants.size.also { constants += value }
            }

        fun bits(
            t: PlanTypeId,
            value: Long,
        ): Int = constant(PlanConstant(t, PlanConstantKind.BITS, value))

        fun aggregate(
            t: PlanTypeId,
            children: List<Int>,
        ): Int = constant(PlanConstant(t, PlanConstantKind.AGGREGATE, references = children))

        fun address(index: Int): Int = constant(PlanConstant(ptr, PlanConstantKind.GLOBAL_ADDRESS, references = listOf(index)))

        fun arrayElementAddress(
            index: Int,
            element: Int,
        ): Int = constant(PlanConstant(ptr, PlanConstantKind.GLOBAL_ARRAY_ELEMENT_ADDRESS, element.toLong(), listOf(index)))

        fun declareTypeInfo(symbol: String): Int =
            declarations.getOrPut(symbol) {
                globals.size.also { globals += PlanGlobal(symbol, tiType, true, null) }
            }

        // 先登记类型符号，确保向后声明引用与后续常量表使用同一身份。
        val ownerSymbols = runtimeNames.mapValues { it.value + ".ti" }
        val classInfoIndices =
            ordered.associate { candidate ->
                candidate.ownerId to declareTypeInfo(ownerSymbols.getValue(candidate.ownerId))
            }
        val rootObjectIndex = if (ordered.isEmpty()) null else declareTypeInfo(rootObjectTypeInfoSymbol)
        val fieldInfoIndices = linkedMapOf<ChirTypeRef, Int>()
        for (candidate in ordered) {
            for (field in candidate.fields) {
                val symbol =
                    fieldTypeSymbols[field.fieldType]
                        ?: throw CodegenLoweringException("missing TypeInfo symbol for field " + field.fieldId, candidate.ownerId)
                fieldInfoIndices[field.fieldType] = declareTypeInfo(symbol)
            }
        }

        // 每个 TypeInfo 关联经过目标 DataLayout 计算的具名对象布局。
        for (candidate in ordered) {
            val source = payloadTypes.getValue(candidate.payloadType)
            check(source.kind == PlanTypeKind.STRUCT)
            val layoutName = "ObjLayout." + runtimeNames.getValue(candidate.ownerId)
            val layout = type(PlanTypeKind.STRUCT, name = layoutName, elements = source.elements.map(::importType))
            val index = classInfoIndices.getValue(candidate.ownerId)
            globals[index] =
                globals[index].copy(
                    attributes = listOf(PlanGlobalAttribute("CFileKlass")),
                    relatedType = layout,
                )
        }

        fun inheritedChain(candidate: ClassTypeInfoCandidate): List<InheritedType> {
            val parents = mutableListOf<ClassTypeInfoCandidate>()
            var current = candidate.parentId
            val seen = hashSetOf<ChirSemanticId>()
            while (current != null) {
                if (!seen.add(current)) throw CodegenLoweringException("cyclic ExtensionDef hierarchy", candidate.ownerId)
                val parent =
                    metadata.candidates[current]
                        ?: throw CodegenLoweringException("missing superclass TypeInfo candidate", candidate.ownerId)
                parents += parent
                current = parent.parentId
            }
            val rootName = rootObjectTypeInfoSymbol.removeSuffix(".ti")
            val root = InheritedType(rootName, requireNotNull(rootObjectIndex))
            val ancestors =
                parents.asReversed().map {
                    InheritedType(runtimeNames.getValue(it.ownerId), classInfoIndices.getValue(it.ownerId))
                }
            val self =
                InheritedType(
                    runtimeNames.getValue(candidate.ownerId),
                    classInfoIndices.getValue(candidate.ownerId),
                )
            return listOf(root) + ancestors + self
        }

        // 保留包组织前缀（a::b），再按官方 IsSameRootPackage 截取首个点前的根包。
        fun rootPackage(runtimeName: String): String = runtimeName.substringBeforeLast(':').substringBefore('.')

        val records = mutableListOf<ExtensionRecord>()
        val classRecordRanges = linkedMapOf<ChirSemanticId, IntRange>()
        for (candidate in ordered) {
            val chain = inheritedChain(candidate)
            if (chain.size > MAX_INHERITED_CLASS_COUNT) {
                throw CodegenLoweringException("inherited class count exceeds CJNative TypeInfo field", candidate.ownerId)
            }
            val start = records.size
            val targetName = runtimeNames.getValue(candidate.ownerId)
            val directParentName =
                candidate.parentId?.let(runtimeNames::getValue)
                    ?: rootObjectTypeInfoSymbol.removeSuffix(".ti")
            for (inherited in chain) {
                val direct = inherited.runtimeName == directParentName
                val samePackage = rootPackage(targetName) == rootPackage(inherited.runtimeName)
                val recordName = targetName + "_ed_" + inherited.runtimeName
                val flags = (0x01 or (if (direct) 0x80 else 0) or (if (samePackage) 0x06 else 0)).toUByte()
                records += ExtensionRecord(candidate, inherited, flags, recordName)
            }
            classRecordRanges[candidate.ownerId] = start until records.size
        }

        // 先声明扩展记录和数组，再建立常量地址，避免依赖声明遍历顺序。
        val extensionRecordIndices =
            records.map { record ->
                globals.size.also { globals += PlanGlobal(record.globalName, extDefType, true, null) }
            }
        val extensionArrayType = type(PlanTypeKind.ARRAY, elements = listOf(ptr), count = records.size + 1)
        val extensionArrayIndex =
            if (records.isEmpty()) {
                null
            } else {
                globals.size.also {
                    globals += PlanGlobal("NonExternalExtensionDefs", extensionArrayType, true, null)
                }
            }

        fun defineTable(
            name: String,
            t: PlanTypeId,
            initializer: Int,
            attribute: String,
            bitmap: Boolean = false,
            alignment: Long = 0,
        ): Int {
            val index = globals.size
            globals +=
                PlanGlobal(
                    name,
                    t,
                    bitmap,
                    null,
                    linkage = if (bitmap) PlanGlobalLinkage.LINK_ONCE_ODR else PlanGlobalLinkage.PRIVATE,
                    visibility = if (bitmap) PlanGlobalVisibility.HIDDEN else PlanGlobalVisibility.DEFAULT,
                    alignment = alignment,
                    initializerConstantIndex = initializer,
                    attributes = listOf(PlanGlobalAttribute(attribute)),
                    unnamedAddress = !bitmap,
                )
            return address(index)
        }

        fun arrayTable(
            name: String,
            element: PlanTypeId,
            values: List<Int>,
            attribute: String,
            alignment: Long = 0,
        ): Int {
            if (values.isEmpty()) return bits(ptr, 0)
            val array = type(PlanTypeKind.ARRAY, elements = listOf(element), count = values.size)
            return defineTable(name, array, aggregate(array, values), attribute, alignment = alignment)
        }

        val classes = linkedMapOf<ChirSemanticId, ClassTypeInfoSupport>()
        for (candidate in ordered) {
            val runtimeName = runtimeNames.getValue(candidate.ownerId)
            val symbol = ownerSymbols.getValue(candidate.ownerId)
            val fieldPointers =
                candidate.fields.map { field ->
                    address(fieldInfoIndices.getValue(field.fieldType))
                }
            val namePointer =
                arrayTable(
                    runtimeName + ".name",
                    i8,
                    (runtimeName.encodeToByteArray() + byteArrayOf(0)).map { bits(i8, it.toLong() and 255) },
                    "CJTypeName",
                    alignment = 1,
                )
            val offsets =
                arrayTable(
                    symbol + ".offsets",
                    i32,
                    candidate.fields.map { bits(i32, it.payloadOffset.toLong()) },
                    "CJTIOffsets",
                )
            val fieldTypes = arrayTable(symbol + ".fields", ptr, fieldPointers, "CJTIFields")
            val gcTibPointer =
                when (val tib = candidate.gcTib) {
                    is CjNative64GcTib.Inline -> {
                        constant(
                            PlanConstant(
                                ptr,
                                PlanConstantKind.TAGGED_NATIVE_POINTER,
                                tib.taggedWord.toLong(),
                            ),
                        )
                    }

                    is CjNative64GcTib.Standard -> {
                        val bitmap = tib.bitmapWords()
                        val bitmapType = type(PlanTypeKind.STRUCT, elements = listOf(i32) + List(bitmap.size) { i8 })
                        val initializer =
                            aggregate(
                                bitmapType,
                                listOf(bits(i32, tib.wordCount.toLong())) +
                                    bitmap.map { bits(i8, it.toLong() and 255) },
                            )
                        defineTable(symbol + ".bitmap", bitmapType, initializer, "CFileGCTib", bitmap = true)
                    }
                }
            val range = classRecordRanges.getValue(candidate.ownerId)
            val parentInfoIndex = candidate.parentId?.let(classInfoIndices::getValue) ?: requireNotNull(rootObjectIndex)
            val extensionPointer = arrayElementAddress(requireNotNull(extensionArrayIndex), range.first)
            val inheritedCount = (INHERITED_CLASS_NUM_FE_FLAG or range.count()).toUShort()
            classes[candidate.ownerId] =
                ClassTypeInfoSupport(
                    candidate.ownerId,
                    symbol,
                    classInfoIndices.getValue(candidate.ownerId),
                    namePointer,
                    offsets,
                    fieldTypes,
                    gcTibPointer,
                    address(parentInfoIndex),
                    extensionPointer,
                    range.first,
                    range.count(),
                    inheritedCount,
                )
        }

        // 上述声明校验已证明无需虚方法表，按官方字段顺序物化记录。
        for ((index, record) in records.withIndex()) {
            val initializer =
                aggregate(
                    extDefType,
                    listOf(
                        bits(i32, 0),
                        bits(i8, 1), // static TypeInfo discriminator
                        bits(i8, record.flags.toLong()),
                        bits(i16, 0), // no virtual methods in this supported subset
                        address(classInfoIndices.getValue(record.target.ownerId)),
                        address(record.inherited.typeInfoGlobalIndex),
                        bits(ptr, 0), // no generic where-condition function
                        bits(ptr, 0), // no virtual function table
                    ),
                )
            val globalIndex = extensionRecordIndices[index]
            globals[globalIndex] =
                globals[globalIndex].copy(
                    linkage = PlanGlobalLinkage.PRIVATE,
                    initializerConstantIndex = initializer,
                    attributes = listOf(PlanGlobalAttribute("CFileMTable")),
                    metadata =
                        listOf(
                            PlanMetadataAttachment(
                                "inheritedType",
                                metadataTable.tuple(listOf(metadataTable.string(record.inherited.runtimeName + ".ti"))),
                            ),
                        ),
                )
        }

        if (extensionArrayIndex != null) {
            val arrayValues = extensionRecordIndices.map(::address) + bits(ptr, 0)
            globals[extensionArrayIndex] =
                globals[extensionArrayIndex].copy(
                    linkage = PlanGlobalLinkage.PRIVATE,
                    initializerConstantIndex = aggregate(extensionArrayType, arrayValues),
                    attributes = listOf(PlanGlobalAttribute("InnerTypeExtensions")),
                )
        }

        val plan =
            LlvmModulePlan(
                moduleName = moduleName,
                targetTriple = targetTriple,
                dataLayout = metadata.payloads.dataLayout,
                types = types,
                functions = emptyList(),
                globals = globals,
                constants = constants,
                metadata = metadataTable.build(),
            )
        plan.validate()

        val layouts = StructuredLlvmNative.queryTypeLayouts(plan.dataLayout, types)
        for (candidate in ordered) {
            val original = metadata.payloads.typeLayouts.getValue(candidate.payloadType)
            val related = requireNotNull(globals[classInfoIndices.getValue(candidate.ownerId)].relatedType)
            require(layouts.getValue(related) == original) { "RelatedType payload layout mismatch" }
        }
        val tiLayout = layouts.getValue(tiType)
        require(
            tiLayout.allocationSize == 96L && tiLayout.abiAlignment == 8L &&
                tiLayout.fieldOffsets ==
                listOf(
                    0L,
                    8L,
                    9L,
                    10L,
                    12L,
                    16L,
                    24L,
                    28L,
                    29L,
                    30L,
                    32L,
                    40L,
                    48L,
                    56L,
                    64L,
                    72L,
                    80L,
                    88L,
                ),
        ) { "target TypeInfo layout differs from the audited SDK 1.2.1 Linux x64 ABI" }
        val extLayout = layouts.getValue(extDefType)
        require(
            extLayout.allocationSize == 40L && extLayout.abiAlignment == 8L &&
                extLayout.fieldOffsets == listOf(0L, 4L, 5L, 6L, 8L, 16L, 24L, 32L),
        ) { "target ExtensionDef layout differs from the audited SDK 1.2.1 Linux x64 ABI" }
        return ClassTypeInfoSupportPlan(
            plan,
            tiType,
            extDefType,
            extensionArrayIndex,
            classes,
            records.mapIndexed { index, record ->
                ClassExtensionDefSupport(
                    record.target.ownerId,
                    record.inherited.runtimeName,
                    record.globalName,
                    extensionRecordIndices[index],
                    record.flags,
                )
            },
        )
    }
}
