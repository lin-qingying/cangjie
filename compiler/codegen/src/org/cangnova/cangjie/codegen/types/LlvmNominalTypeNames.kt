package org.cangnova.cangjie.codegen.types

import org.cangnova.cangjie.chir.core.type.*
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.codegen.ir.sanitizeIdentifier

/**
 * LLVM nominal identified type 的分类与名称前缀。
 */
internal enum class LlvmNominalTypeKind(
    val prefix: String,
) {
    TYPE("type"),
    STRUCT("struct"),
    CLASS("class"),
    ENUM("enum"),
    VARRAY("varray"),
    BOX("box"),
    THIS("this"),
}

/**
 * 后端统一的 LLVM identified type 命名入口。
 *
 * CHIR 名称可能包含包路径、泛型实参或编译期展示字符；所有 LLVM 类型声明和类型引用
 * 必须经过同一个规范化函数，避免声明处和使用处生成不同的 `%struct.*` 名称。
 */
internal fun llvmNominalTypeName(
    kind: LlvmNominalTypeKind,
    rawName: String,
): String = "${kind.prefix}.${sanitizeIdentifier(rawName, kind.prefix)}"

/**
 * 根据 CHIR nominal 类型生成统一的 LLVM identified type 名称。
 */
internal fun llvmNominalTypeName(type: ChirType): String = when (type) {
    is ChirNamedType -> llvmNominalTypeName(LlvmNominalTypeKind.TYPE, nominalRawName(type.name, type.typeArguments))
    is ChirStructType -> llvmNominalTypeName(LlvmNominalTypeKind.STRUCT, nominalRawName(type.name, type.typeArguments))
    is ChirClassType -> llvmNominalTypeName(LlvmNominalTypeKind.CLASS, nominalRawName(type.name, type.typeArguments))
    is ChirEnumType -> llvmNominalTypeName(LlvmNominalTypeKind.ENUM, nominalRawName(type.name, type.typeArguments))
    is ChirVArrayType -> llvmNominalTypeName(LlvmNominalTypeKind.VARRAY, "${type.size}.${type.elementType.renderName}")
    is ChirBoxType -> llvmNominalTypeName(LlvmNominalTypeKind.BOX, type.boxedType.renderName)
    is ChirThisType -> llvmNominalTypeName(LlvmNominalTypeKind.THIS, type.ownerTypeName)
    else -> throw CodegenLoweringException("type ${type.renderName} is not an LLVM nominal type", null)
}

private fun nominalRawName(
    baseName: String,
    typeArguments: List<ChirTypeRef>,
): String {
    if (typeArguments.isEmpty()) return baseName
    return buildString {
        append(baseName)
        append('<')
        append(typeArguments.joinToString(",") { it.renderName })
        append('>')
    }
}
