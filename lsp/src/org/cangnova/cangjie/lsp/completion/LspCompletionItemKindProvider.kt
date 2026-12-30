package org.cangnova.cangjie.lsp.completion

import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionIdentityKind
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionSymbolKind
import org.eclipse.lsp4j.CompletionItemKind as LspCompletionItemKind

/**
 * 把仓颉候选映射成 LSP 的 `CompletionItemKind`。
 *
 * 刻意**不一律降级为 `Text`**：客户端据此选图标与分组，全 `Text` 会让候选列表失去可读性
 * （旧实现正是这样，见设计 §7.11.5）。
 *
 * 判定只用快照里确实冻结了的事实，不猜：
 * - [CompletionSnapshot.kind]：候选是什么形状（局部/成员/顶层/关键字/…）；
 * - [CompletionSnapshot.identity]`.kind`：是类型、是符号，还是关键字/包/文档这类非符号；
 * - [CompletionSnapshot.tailText]：签名渲染文本，可调用候选以 `(` 开头（与 IDE 侧同一判据）。
 *
 * 快照里的 [CompletionSymbolKind] 提供声明的具体形态：类型身份按它细分为
 * Class/Interface/Struct/Enum，枚举构造器一律 EnumMember；其余无法回答的细节
 * 取 LSP 中性项并在下文注明——宁可给中性类别，也不按名字或文本去猜。
 */
object LspCompletionItemKindProvider {
    /**
     * 取候选在 LSP 协议下的类别。
     */
    fun kindOf(snapshot: CompletionSnapshot): LspCompletionItemKind =
        when (snapshot.identity.kind) {
            // 身份说是「类型」时按声明形态细分；形态未知/类型别名取中性的 Class。
            CompletionIdentityKind.TYPE -> {
                when (snapshot.symbolKind) {
                    CompletionSymbolKind.INTERFACE -> LspCompletionItemKind.Interface
                    CompletionSymbolKind.STRUCT -> LspCompletionItemKind.Struct
                    CompletionSymbolKind.ENUM -> LspCompletionItemKind.Enum
                    else -> LspCompletionItemKind.Class
                }
            }

            CompletionIdentityKind.PACKAGE -> {
                LspCompletionItemKind.Module
            }

            CompletionIdentityKind.KEYWORD -> {
                LspCompletionItemKind.Keyword
            }

            CompletionIdentityKind.NAMED_ARGUMENT -> {
                LspCompletionItemKind.Property
            }

            CompletionIdentityKind.ENUM_ENTRY -> {
                LspCompletionItemKind.EnumMember
            }

            CompletionIdentityKind.DECLARATION_SUGGESTION -> {
                LspCompletionItemKind.Snippet
            }

            // 文档标签/引用不是语言符号，LSP 无对应类别：`Text` 在这里是**准确**而不是降级。
            CompletionIdentityKind.DOCUMENTATION -> {
                LspCompletionItemKind.Text
            }

            CompletionIdentityKind.SYMBOL -> {
                symbolKindOf(snapshot)
            }
        }

    /**
     * 符号候选的细分类别。
     *
     * 形状与签名两维合用：局部/成员/顶层决定「函数还是值」，枚举项单独成类，
     * 签名文本（可调用候选以 `(` 开头）决定同一族里的具体项。
     * 仓颉的成员既可写字段也可写 `prop`，快照不区分，故成员的非调用形态取 `Field`。
     */
    private fun symbolKindOf(snapshot: CompletionSnapshot): LspCompletionItemKind {
        // 声明形态比「成员/顶层」形状更精确：实例接收者上的枚举项在快照里是 MEMBER，
        // 只有 symbolKind 仍标着 ENUM_CONSTRUCTOR。
        if (snapshot.symbolKind == CompletionSymbolKind.ENUM_CONSTRUCTOR) {
            return LspCompletionItemKind.EnumMember
        }
        return when (snapshot.kind) {
            CompletionItemKind.LOCAL -> {
                LspCompletionItemKind.Variable
            }

            CompletionItemKind.TYPE_PARAMETER -> {
                LspCompletionItemKind.TypeParameter
            }

            // 枚举项以 `SYMBOL` 身份到达时形状仍是 `ENUM_ENTRY`；带 payload 的枚举构造也是枚举项。
            CompletionItemKind.ENUM_ENTRY -> {
                LspCompletionItemKind.EnumMember
            }

            CompletionItemKind.MEMBER,
            CompletionItemKind.STATIC_MEMBER,
            CompletionItemKind.EXTEND_MEMBER,
            CompletionItemKind.IMPORT_MEMBER,
            -> {
                if (snapshot.isCallableShape) LspCompletionItemKind.Method else LspCompletionItemKind.Field
            }

            CompletionItemKind.TOP_LEVEL -> {
                if (snapshot.isCallableShape) LspCompletionItemKind.Function else LspCompletionItemKind.Variable
            }

        /*
         * 其余形状不该以 SYMBOL 身份出现（身份与形状由同一批候选构造同时给出）。
         * 真出现时不假装认得：给 `Text` 并留下中性结果，比按形状硬套一个错类别好。
         */
            else -> {
                LspCompletionItemKind.Text
            }
        }
    }

    /**
     * 候选是否呈调用形态。
     *
     * 判据取签名文本的首字符：可调用候选的签名渲染以参数列表开头（`(a: A): R`），
     * 值的类型文本不带括号。空签名按「不是调用」处理——它是值而不是函数。
     */
    private val CompletionSnapshot.isCallableShape: Boolean
        get() = tailText.startsWith("(")
}
