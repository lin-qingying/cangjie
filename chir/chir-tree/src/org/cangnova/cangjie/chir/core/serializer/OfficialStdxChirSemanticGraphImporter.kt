package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.checker.ChirValidationReportFormatter
import org.cangnova.cangjie.chir.core.checker.DefaultChirSourceSemanticGraphValidator
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticDomain
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticGraph
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticNode
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticNodeId
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticTable
import org.cangnova.cangjie.chir.core.model.ChirSourceSemanticValue
import java.util.Collections

/** 将官方 Stdx CHIR 语义包导入仓内完整源语义图的契约。 */
interface OfficialStdxChirSemanticGraphImporter {
    /** 保留完整四域根向量和所有嵌套表，引用先登记身份后解析，转换失败时不发布部分图。 */
    fun import(
        packageSemanticId: ChirSemanticId,
        semanticPackage: OfficialStdxChirSemanticPackage,
    ): ChirSourceSemanticGraph
}

/**
 * 以两阶段身份登记与引用解析构造官方 Stdx CHIR 的仓内源语义图。
 *
 * 第一阶段为全部顶层 ID 注册仓内身份；第二阶段递归转换所有字段并解析跨域前向引用。只有每个根表和
 * 每条嵌套引用都成功转换后才返回不可变图。
 */
class DefaultOfficialStdxChirSemanticGraphImporter : OfficialStdxChirSemanticGraphImporter {
    override fun import(
        packageSemanticId: ChirSemanticId,
        semanticPackage: OfficialStdxChirSemanticPackage,
    ): ChirSourceSemanticGraph {
        val ids = OfficialStdxChirSemanticIdMap(packageSemanticId, semanticPackage)
        val nodes = LinkedHashMap<ChirSourceSemanticNodeId, ChirSourceSemanticNode>(semanticPackage.tableCount)
        val roots = linkedMapOf<ChirSourceSemanticDomain, List<ChirSourceSemanticNodeId>>()

        fun importDomain(
            officialDomain: OfficialStdxChirTableDomain,
            indexedTables: List<OfficialStdxChirIndexedTable>,
        ) {
            val domain = officialDomain.toChirDomain()
            val domainRoots = ArrayList<ChirSourceSemanticNodeId>(indexedTables.size)
            indexedTables.forEach { indexed ->
                if (indexed.unionTag == 0.toUByte() || indexed.table.schemaType == "NONE") {
                    throw OfficialStdxChirFormatException(
                        "Official Stdx CHIR $officialDomain#${indexed.id} has no registered union variant",
                    )
                }
                val id = ChirSourceSemanticNodeId(domain, ids.idOf(officialDomain, indexed.id))
                val node = ChirSourceSemanticNode(
                    id = id,
                    unionTag = indexed.unionTag,
                    table = importTable(indexed.table, ids),
                )
                if (nodes.put(id, node) != null) {
                    throw OfficialStdxChirFormatException(
                        "Official Stdx CHIR $officialDomain#${indexed.id} was registered more than once",
                    )
                }
                domainRoots += id
            }
            roots[domain] = Collections.unmodifiableList(domainRoots)
        }

        importDomain(OfficialStdxChirTableDomain.TYPE, semanticPackage.types)
        importDomain(OfficialStdxChirTableDomain.VALUE, semanticPackage.values)
        importDomain(OfficialStdxChirTableDomain.EXPRESSION, semanticPackage.expressions)
        importDomain(OfficialStdxChirTableDomain.DEFINITION, semanticPackage.definitions)

        val graph = ChirSourceSemanticGraph(
            packageSemanticId = packageSemanticId,
            roots = Collections.unmodifiableMap(roots),
            nodes = Collections.unmodifiableMap(nodes),
            metadata = importMetadata(semanticPackage.metadata, ids),
        )
        val validation = DefaultChirSourceSemanticGraphValidator().validate(graph)
        if (validation.hasErrors) {
            throw OfficialStdxChirFormatException(ChirValidationReportFormatter.render(validation))
        }
        return graph
    }

    private fun importTable(
        source: OfficialStdxChirSemanticTable,
        ids: OfficialStdxChirSemanticIdMap,
    ): ChirSourceSemanticTable {
        if (source.schemaType.isBlank()) {
            throw OfficialStdxChirFormatException("Official Stdx CHIR contains a table with no schema type")
        }
        val fields = LinkedHashMap<String, ChirSourceSemanticValue>(source.fields.size)
        source.fields.forEach { (name, value) ->
            if (name.isBlank()) {
                throw OfficialStdxChirFormatException(
                    "Official Stdx CHIR ${source.schemaType} contains a field with no schema name",
                )
            }
            fields[name] = importValue(value, ids)
        }
        return ChirSourceSemanticTable(source.schemaType, Collections.unmodifiableMap(fields))
    }

    private fun importValue(
        source: OfficialStdxChirSemanticValue,
        ids: OfficialStdxChirSemanticIdMap,
    ): ChirSourceSemanticValue = when (source) {
        OfficialStdxChirSemanticValue.NullValue -> ChirSourceSemanticValue.NullValue
        is OfficialStdxChirSemanticValue.Scalar -> ChirSourceSemanticValue.Scalar(source.value)
        is OfficialStdxChirSemanticValue.Bytes -> ChirSourceSemanticValue.Bytes(
            Collections.unmodifiableList(source.toByteArray().toList()),
        )
        is OfficialStdxChirSemanticValue.Reference -> if (source.id == 0L) {
            ChirSourceSemanticValue.NullValue
        } else {
            val target = ChirSourceSemanticNodeId(source.domain.toChirDomain(), ids.idOf(source))
            ChirSourceSemanticValue.Reference(target)
        }
        is OfficialStdxChirSemanticValue.Sequence -> ChirSourceSemanticValue.Sequence(
            Collections.unmodifiableList(source.values.map { importValue(it, ids) }),
        )
        is OfficialStdxChirSemanticValue.Table -> ChirSourceSemanticValue.Table(importTable(source.value, ids))
        is OfficialStdxChirSemanticValue.Union -> {
            if (source.discriminant == 0 || source.variant.isBlank() || source.variant == "NONE") {
                throw OfficialStdxChirFormatException("Official Stdx CHIR contains an unregistered nested union variant")
            }
            ChirSourceSemanticValue.Union(
                discriminant = source.discriminant,
                variant = source.variant,
                value = importTable(source.value, ids),
            )
        }
    }

    private fun importMetadata(
        metadata: OfficialStdxChirPackageMetadata,
        ids: OfficialStdxChirSemanticIdMap,
    ): Map<String, ChirSourceSemanticValue> = Collections.unmodifiableMap(
        linkedMapOf(
            "sourceFormat" to ChirSourceSemanticValue.Scalar("official-stdx-chir"),
            "name" to metadata.name.toSourceValue(),
            "path" to metadata.path.toSourceValue(),
            "accessLevel" to ChirSourceSemanticValue.Scalar(metadata.accessLevel.name),
            "phase" to ChirSourceSemanticValue.Scalar(metadata.phase.name),
            "packageInitFunction" to metadata.packageInitFunctionId.toValueReference(ids),
            "packageLiteralInitFunction" to metadata.packageLiteralInitFunctionId.toValueReference(ids),
        ),
    )

    private fun String?.toSourceValue(): ChirSourceSemanticValue =
        this?.let(ChirSourceSemanticValue::Scalar) ?: ChirSourceSemanticValue.NullValue

    private fun UInt.toValueReference(ids: OfficialStdxChirSemanticIdMap): ChirSourceSemanticValue =
        if (this == 0u) {
            ChirSourceSemanticValue.NullValue
        } else {
            ChirSourceSemanticValue.Reference(
                ChirSourceSemanticNodeId(
                    ChirSourceSemanticDomain.VALUE,
                    ids.idOf(OfficialStdxChirTableDomain.VALUE, this),
                ),
            )
        }

    private fun OfficialStdxChirTableDomain.toChirDomain(): ChirSourceSemanticDomain = when (this) {
        OfficialStdxChirTableDomain.TYPE -> ChirSourceSemanticDomain.TYPE
        OfficialStdxChirTableDomain.VALUE -> ChirSourceSemanticDomain.VALUE
        OfficialStdxChirTableDomain.EXPRESSION -> ChirSourceSemanticDomain.EXPRESSION
        OfficialStdxChirTableDomain.DEFINITION -> ChirSourceSemanticDomain.DEFINITION
    }
}
