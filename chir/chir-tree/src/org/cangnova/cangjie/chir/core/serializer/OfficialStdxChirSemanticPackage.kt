package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.CHIRPackage
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.CHIRPackageT
import java.lang.reflect.Array as ReflectArray
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import java.util.IdentityHashMap

/**
 * 官方 Stdx CHIR 表在仓内语义图中的无损表示。
 *
 * 顶层表保留官方独立的索引域和 1-based ID；嵌套表、union、字段值与向量都从对应版本 schema
 * 解包，不把 FlatBuffers 运行时表对象暴露给 CHIR 链接器或后端。
 */
class OfficialStdxChirSemanticPackage internal constructor(
    val metadata: OfficialStdxChirPackageMetadata,
    val types: List<OfficialStdxChirIndexedTable>,
    val values: List<OfficialStdxChirIndexedTable>,
    val expressions: List<OfficialStdxChirIndexedTable>,
    val definitions: List<OfficialStdxChirIndexedTable>,
) {
    val tableCount: Int
        get() = types.size + values.size + expressions.size + definitions.size
}

/** 一个官方 union 向量中的完整类型化表及其域内 ID。 */
data class OfficialStdxChirIndexedTable(
    val domain: OfficialStdxChirTableDomain,
    val id: UInt,
    val unionTag: UByte,
    val table: OfficialStdxChirSemanticTable,
)

/** 官方 schema 表的不可变字段视图。 */
data class OfficialStdxChirSemanticTable(
    val schemaType: String,
    val fields: Map<String, OfficialStdxChirSemanticValue>,
)

/** 官方 CHIR 表字段值；表与 union 在图中保留为不同节点种类。 */
sealed interface OfficialStdxChirSemanticValue {
    data object NullValue : OfficialStdxChirSemanticValue

    data class Scalar(val value: Any) : OfficialStdxChirSemanticValue

    data class Bytes(private val value: ByteArray) : OfficialStdxChirSemanticValue {
        fun toByteArray(): ByteArray = value.copyOf()
    }

    data class Reference(
        val domain: OfficialStdxChirTableDomain,
        val id: Long,
    ) : OfficialStdxChirSemanticValue

    data class Sequence(val values: List<OfficialStdxChirSemanticValue>) : OfficialStdxChirSemanticValue

    data class Table(val value: OfficialStdxChirSemanticTable) : OfficialStdxChirSemanticValue

    data class Union(
        val discriminant: Int,
        val variant: String,
        val value: OfficialStdxChirSemanticTable,
    ) : OfficialStdxChirSemanticValue
}

/**
 * 将官方 Stdx CHIR FlatBuffers 图导入仓内的不可变语义图。
 *
 * 根表和顶层向量边界先由 wire decoder 检查；之后使用同一版本 schema 生成的 object API 解包全部
 * 嵌套表，再复制到不依赖生成类的语义模型。任何解包或复制失败都会在返回包之前拒绝输入。
 */
object OfficialStdxChirSemanticPackageDecoder {
    fun decode(bytes: ByteArray): OfficialStdxChirSemanticPackage {
        val stableBytes = bytes.copyOf()
        val wirePackage = OfficialStdxChirWirePackageDecoder.decode(stableBytes)
        return try {
            val buffer = ByteBuffer.wrap(stableBytes).order(ByteOrder.LITTLE_ENDIAN)
            val decoded = CHIRPackage.getRootAsCHIRPackage(buffer).unpack()
            import(decoded, wirePackage)
        } catch (exception: OfficialStdxChirFormatException) {
            throw exception
        } catch (exception: Exception) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR package contains an invalid nested table graph: " +
                    (exception.message ?: exception.javaClass.simpleName),
                exception,
            )
        }
    }

    private fun import(
        decoded: CHIRPackageT,
        wirePackage: OfficialStdxChirWirePackage,
    ): OfficialStdxChirSemanticPackage {
        val types = importUnionVector(
            decoded = decoded.types,
            references = wirePackage.typeReferences,
            domain = OfficialStdxChirTableDomain.TYPE,
        )
        val values = importUnionVector(
            decoded = decoded.values,
            references = wirePackage.valueReferences,
            domain = OfficialStdxChirTableDomain.VALUE,
        )
        val expressions = importUnionVector(
            decoded = decoded.exprs,
            references = wirePackage.expressionReferences,
            domain = OfficialStdxChirTableDomain.EXPRESSION,
        )
        val definitions = importUnionVector(
            decoded = decoded.defs,
            references = wirePackage.definitionReferences,
            domain = OfficialStdxChirTableDomain.DEFINITION,
        )

        val semanticPackage = OfficialStdxChirSemanticPackage(
            metadata = wirePackage.metadata,
            types = types,
            values = values,
            expressions = expressions,
            definitions = definitions,
        )
        validateReferences(semanticPackage)
        return semanticPackage
    }

    private fun importUnionVector(
        decoded: Array<*>?,
        references: List<OfficialStdxChirTableReference>,
        domain: OfficialStdxChirTableDomain,
    ): List<OfficialStdxChirIndexedTable> {
        if (decoded == null && references.isNotEmpty()) {
            throw OfficialStdxChirFormatException("Official Stdx CHIR $domain vector was lost during import")
        }
        if ((decoded?.size ?: 0) != references.size) {
            throw OfficialStdxChirFormatException("Official Stdx CHIR $domain vector changed size during import")
        }

        return Collections.unmodifiableList(
            references.mapIndexed { index, reference ->
                val union = checkNotNull(decoded?.get(index)) {
                    "Official Stdx CHIR $domain entry ${index + 1} has no union payload"
                }
                val discriminant = invokeGetter(union, "getType") as? Number
                    ?: throw OfficialStdxChirFormatException(
                        "Official Stdx CHIR $domain entry ${index + 1} has no numeric union discriminant",
                    )
                if (discriminant.toInt().toUByte() != reference.unionTag) {
                    throw OfficialStdxChirFormatException(
                        "Official Stdx CHIR $domain entry ${index + 1} changed union tag during import",
                    )
                }
                val payload = invokeGetter(union, "getValue")
                    ?: throw OfficialStdxChirFormatException(
                        "Official Stdx CHIR $domain entry ${index + 1} has no table payload",
                    )
                val table = importTable(payload, IdentityHashMap())
                OfficialStdxChirIndexedTable(
                    domain = domain,
                    id = reference.id,
                    unionTag = reference.unionTag,
                    table = table,
                )
            },
        )
    }

    private fun importValue(
        value: Any?,
        activeTables: IdentityHashMap<Any, Unit>,
        referenceDomain: OfficialStdxChirTableDomain? = null,
    ): OfficialStdxChirSemanticValue = when {
        value == null -> OfficialStdxChirSemanticValue.NullValue
        value is ByteArray -> {
            if (referenceDomain != null) {
                throw OfficialStdxChirFormatException("Official Stdx CHIR reference field has a byte vector")
            }
            OfficialStdxChirSemanticValue.Bytes(value.copyOf())
        }
        value.javaClass.isArray -> {
            val values = List(ReflectArray.getLength(value)) { index ->
                importValue(ReflectArray.get(value, index), activeTables, referenceDomain)
            }
            OfficialStdxChirSemanticValue.Sequence(Collections.unmodifiableList(values))
        }
        referenceDomain != null && value is Number -> OfficialStdxChirSemanticValue.Reference(
            domain = referenceDomain,
            id = value.toLong(),
        )
        referenceDomain != null -> throw OfficialStdxChirFormatException(
            "Official Stdx CHIR reference field has a non-numeric value",
        )
        value.javaClass.simpleName.endsWith("Union") -> {
            val discriminant = (invokeGetter(value, "getType") as? Number)?.toInt()
                ?: throw OfficialStdxChirFormatException("Official Stdx CHIR nested union has no discriminant")
            val payload = invokeGetter(value, "getValue")
                ?: return OfficialStdxChirSemanticValue.Union(discriminant, "NONE", emptyTable("NONE"))
            OfficialStdxChirSemanticValue.Union(
                discriminant = discriminant,
                variant = schemaType(payload),
                value = importTable(payload, activeTables),
            )
        }
        value.javaClass.simpleName.endsWith("T") -> {
            OfficialStdxChirSemanticValue.Table(importTable(value, activeTables))
        }
        else -> OfficialStdxChirSemanticValue.Scalar(value)
    }

    private fun importTable(
        source: Any,
        activeTables: IdentityHashMap<Any, Unit>,
    ): OfficialStdxChirSemanticTable {
        if (activeTables.put(source, Unit) != null) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR nested table graph contains a cycle at ${schemaType(source)}",
            )
        }
        try {
            val fields = LinkedHashMap<String, OfficialStdxChirSemanticValue>()
            propertyGetters(source.javaClass).forEach { (propertyName, getter) ->
                val value = try {
                    getter.invoke(source)
                } catch (exception: ReflectiveOperationException) {
                    throw OfficialStdxChirFormatException(
                        "Could not import ${schemaType(source)}.$propertyName",
                        exception,
                    )
                }
                fields[propertyName] = importValue(
                    value,
                    activeTables,
                    OfficialStdxChirReferenceSemantics.referenceDomain(schemaType(source), propertyName),
                )
            }
            return OfficialStdxChirSemanticTable(
                schemaType = schemaType(source),
                fields = Collections.unmodifiableMap(fields),
            )
        } finally {
            activeTables.remove(source)
        }
    }

    private fun propertyGetters(type: Class<*>): List<Pair<String, Method>> {
        val getters = type.methods.asSequence()
            .filter { method ->
                !Modifier.isStatic(method.modifiers) &&
                    method.parameterCount == 0 &&
                    method.returnType != Void.TYPE &&
                    method.name.startsWith("get") &&
                    method.name.length > 3 &&
                    method.declaringClass.packageName == type.packageName &&
                    method.declaringClass.simpleName.endsWith("T")
            }
            .map { method ->
                method.name.removePrefix("get").replaceFirstChar(Char::lowercaseChar) to method
            }
            .distinctBy { (fieldName, _) -> fieldName }
            .sortedBy { (fieldName, _) -> fieldName }
            .toList()
        if (getters.isEmpty()) {
            throw OfficialStdxChirFormatException("Generated official CHIR table ${type.name} has no field getters")
        }
        return getters
    }

    private fun invokeGetter(receiver: Any, name: String): Any? {
        val getter = receiver.javaClass.methods.singleOrNull {
            it.name == name && it.parameterCount == 0 && !Modifier.isStatic(it.modifiers)
        } ?: throw OfficialStdxChirFormatException(
            "Generated official CHIR union ${receiver.javaClass.name} has no $name accessor",
        )
        return try {
            getter.invoke(receiver)
        } catch (exception: ReflectiveOperationException) {
            throw OfficialStdxChirFormatException("Could not read official CHIR union $name", exception)
        }
    }

    private fun schemaType(value: Any): String = value.javaClass.simpleName.removeSuffix("T")

    private fun emptyTable(type: String) = OfficialStdxChirSemanticTable(type, emptyMap())

    private fun validateReferences(semanticPackage: OfficialStdxChirSemanticPackage) {
        val tablesByDomain = mapOf(
            OfficialStdxChirTableDomain.TYPE to semanticPackage.types,
            OfficialStdxChirTableDomain.VALUE to semanticPackage.values,
            OfficialStdxChirTableDomain.EXPRESSION to semanticPackage.expressions,
            OfficialStdxChirTableDomain.DEFINITION to semanticPackage.definitions,
        )
        val domainSizes = tablesByDomain.mapValues { it.value.size.toLong() }
        tablesByDomain.forEach { (domain, indexedTables) ->
            indexedTables.forEach { indexed ->
                validateTopLevelIdentity(indexed, domain)
                validateTableReferences(indexed.table, domainSizes, "${domain.name}#${indexed.id}")
            }
        }
        semanticPackageMetadataReferences(semanticPackage, domainSizes)
    }

    private fun validateTopLevelIdentity(
        indexed: OfficialStdxChirIndexedTable,
        domain: OfficialStdxChirTableDomain,
    ) {
        if (indexed.id == 0u) {
            throw OfficialStdxChirFormatException("Official Stdx CHIR $domain entry has invalid zero ID")
        }
        val identity = OfficialStdxChirReferenceSemantics.identityField(domain) ?: return
        val (identityType, identityField) = identity
        val matches = buildList {
            fun visit(table: OfficialStdxChirSemanticTable) {
                if (table.schemaType == identityType) add(table)
                table.fields.values.forEach { value ->
                    when (value) {
                        is OfficialStdxChirSemanticValue.Table -> visit(value.value)
                        is OfficialStdxChirSemanticValue.Union -> visit(value.value)
                        is OfficialStdxChirSemanticValue.Sequence -> value.values.forEach { nested ->
                            when (nested) {
                                is OfficialStdxChirSemanticValue.Table -> visit(nested.value)
                                is OfficialStdxChirSemanticValue.Union -> visit(nested.value)
                                else -> Unit
                            }
                        }
                        is OfficialStdxChirSemanticValue.Bytes,
                        OfficialStdxChirSemanticValue.NullValue,
                        is OfficialStdxChirSemanticValue.Reference,
                        is OfficialStdxChirSemanticValue.Scalar,
                        -> Unit
                    }
                }
            }
            visit(indexed.table)
        }
        if (matches.size != 1) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR $domain entry ${indexed.id} contains ${matches.size} $identityType identity tables",
            )
        }
        val id = (matches.single().fields[identityField] as? OfficialStdxChirSemanticValue.Scalar)?.value as? Number
            ?: throw OfficialStdxChirFormatException(
                "Official Stdx CHIR $domain entry ${indexed.id} has no numeric $identityField identity",
            )
        if (id.toLong() != indexed.id.toLong()) {
            throw OfficialStdxChirFormatException(
                "Official Stdx CHIR $domain entry ${indexed.id} disagrees with its $identityField value ${id.toLong()}",
            )
        }
    }

    private fun validateTableReferences(
        table: OfficialStdxChirSemanticTable,
        domainSizes: Map<OfficialStdxChirTableDomain, Long>,
        path: String,
    ) {
        table.fields.forEach { (field, value) ->
            validateValueReferences(value, domainSizes, "$path.${table.schemaType}.$field")
        }
    }

    private fun validateValueReferences(
        value: OfficialStdxChirSemanticValue,
        domainSizes: Map<OfficialStdxChirTableDomain, Long>,
        path: String,
    ) {
        when (value) {
            is OfficialStdxChirSemanticValue.Reference -> {
                val size = checkNotNull(domainSizes[value.domain])
                if (value.id < 0L || value.id > 0xFFFF_FFFFL || value.id > size) {
                    throw OfficialStdxChirFormatException(
                        "Official Stdx CHIR reference ${value.domain}#${value.id} is out of range at $path",
                    )
                }
            }

            is OfficialStdxChirSemanticValue.Table -> validateTableReferences(value.value, domainSizes, path)
            is OfficialStdxChirSemanticValue.Union -> validateTableReferences(value.value, domainSizes, path)
            is OfficialStdxChirSemanticValue.Sequence -> value.values.forEachIndexed { index, nested ->
                validateValueReferences(nested, domainSizes, "$path[$index]")
            }

            is OfficialStdxChirSemanticValue.Bytes,
            OfficialStdxChirSemanticValue.NullValue,
            is OfficialStdxChirSemanticValue.Scalar,
            -> Unit
        }
    }

    private fun semanticPackageMetadataReferences(
        semanticPackage: OfficialStdxChirSemanticPackage,
        domainSizes: Map<OfficialStdxChirTableDomain, Long>,
    ) {
        listOf(
            OfficialStdxChirTableDomain.VALUE to semanticPackage.metadata.packageInitFunctionId,
            OfficialStdxChirTableDomain.VALUE to semanticPackage.metadata.packageLiteralInitFunctionId,
        ).forEach { (domain, id) ->
            if (id.toLong() > checkNotNull(domainSizes[domain])) {
                throw OfficialStdxChirFormatException(
                    "Official Stdx CHIR package initialization reference $domain#$id is out of range",
                )
            }
        }
    }
}
