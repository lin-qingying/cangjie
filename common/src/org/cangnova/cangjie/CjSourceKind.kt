package org.cangnova.cangjie

/**
 * 源文件种类。
 *
 * 与 [org.cangnova.cangjie.source.CjSourceElementKind]（真/假来源）正交：
 * 后者描述"这个元素是否来自真实源码"，本类型描述"这个文件承载的是实现还是声明"。
 */
enum class CjSourceKind {
    /** `.cj` 实现源文件。 */
    SOURCE,

    /** `.cj.d` 声明源文件。 */
    DECLARATION,

    /** `.cj.macrocall` 宏调用文件（由 `CangJieMacroCallFileType` 承载）。 */
    MACRO_CALL,
    ;

    /** 该种类是否为声明文件。 */
    val isDeclaration: Boolean get() = this == DECLARATION

    companion object {
        /** 官方 `CJ_D_FILE_EXTENSION`。 */
        const val DECLARATION_SUFFIX: String = ".cj.d"

        /** 官方 `CJ_EXTENSION`。 */
        const val SOURCE_SUFFIX: String = ".cj"

        /** `.cj.macrocall` 后缀（宏调用文件）。 */
        const val MACRO_CALL_SUFFIX: String = ".cj.macrocall"

        /** `.macrocall` 后缀（编译器 `--debug-macro` 产出的宏展开调试输出文件）。 */
        const val MACRO_CALL_OUTPUT_SUFFIX: String = ".macrocall"

        /**
         * 判断文件名是否对应真正的仓颉实现源文件。
         *
         * [fromFileName] 有意把未知后缀归为 [SOURCE]，因为二进制索引也会把 `.cjo`
         * 暴露为仓颉 PSI；需要枚举编译输入时必须再检查官方 `.cj` 后缀。
         */
        fun isSourceFileName(name: String): Boolean =
            name.length > SOURCE_SUFFIX.length && name.endsWith(SOURCE_SUFFIX)

        /**
         * 判断文件名是否为宏展开输出产物（如 `foo.cj.macrocall`、`foo.macrocall`）。
         *
         * 此类文件由编译器 `--debug-macro` 生成，仅用于编辑器浏览与宏调试定位，
         * 不属于编译单元源码，绝不应建立 Stub、进入符号索引或参与语义声明收集。
         */
        fun isMacroCallOutputFileName(name: String): Boolean =
            name.length > MACRO_CALL_OUTPUT_SUFFIX.length &&
                name.endsWith(MACRO_CALL_OUTPUT_SUFFIX, ignoreCase = true)

        /**
         * 按文件名判定种类。
         *
         * 对齐官方 `HasCJDExtension`：字面后缀匹配，且后缀之前必须存在非空文件名。
         * 因此 `.cj.d` 与 `a.cj.d` 判定不同 —— 前者返回 [SOURCE]。
         */
        fun fromFileName(name: String): CjSourceKind = when {
            name.length > MACRO_CALL_SUFFIX.length && name.endsWith(MACRO_CALL_SUFFIX) -> MACRO_CALL
            name.length > DECLARATION_SUFFIX.length && name.endsWith(DECLARATION_SUFFIX) -> DECLARATION
            else -> SOURCE
        }
    }
}
