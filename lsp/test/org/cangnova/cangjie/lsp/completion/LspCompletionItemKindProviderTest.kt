package org.cangnova.cangjie.lsp.completion

import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionIdentityKind
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionOrigin
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionSymbolKind
import org.cangnova.cangjie.ide.completion.impl.shared.completionSnapshot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.eclipse.lsp4j.CompletionItemKind as LspCompletionItemKind

/**
 * 候选类别映射的纯单元测试。
 *
 * 覆盖 [LspCompletionItemKindProvider] 的每条分支：身份类别优先、符号形状 + 签名形态决定函数/值，
 * 未知组合回落到 `Text` 而不是猜一个错类别。
 */
class LspCompletionItemKindProviderTest {
    /**
     * 非符号身份各自映射到协议类别，不统一降级为 `Text`。
     */
    @Test
    fun `identity kinds map to protocol kinds`() {
        assertEquals(LspCompletionItemKind.Class, kindOf(CompletionIdentityKind.TYPE))
        assertEquals(LspCompletionItemKind.Module, kindOf(CompletionIdentityKind.PACKAGE))
        assertEquals(LspCompletionItemKind.Keyword, kindOf(CompletionIdentityKind.KEYWORD))
        assertEquals(LspCompletionItemKind.Property, kindOf(CompletionIdentityKind.NAMED_ARGUMENT))
        assertEquals(LspCompletionItemKind.EnumMember, kindOf(CompletionIdentityKind.ENUM_ENTRY))
        assertEquals(LspCompletionItemKind.Snippet, kindOf(CompletionIdentityKind.DECLARATION_SUGGESTION))
        assertEquals(LspCompletionItemKind.Text, kindOf(CompletionIdentityKind.DOCUMENTATION))
    }

    /**
     * 类型身份按声明形态细分：interface/struct/enum 不再统一落到 Class。
     */
    @Test
    fun `type identity refines class interface struct and enum`() {
        assertEquals(
            LspCompletionItemKind.Interface,
            LspCompletionItemKindProvider.kindOf(
                snapshotWithSymbolKind(CompletionSymbolKind.INTERFACE),
            ),
        )
        assertEquals(
            LspCompletionItemKind.Struct,
            LspCompletionItemKindProvider.kindOf(
                snapshotWithSymbolKind(CompletionSymbolKind.STRUCT),
            ),
        )
        assertEquals(
            LspCompletionItemKind.Enum,
            LspCompletionItemKindProvider.kindOf(
                snapshotWithSymbolKind(CompletionSymbolKind.ENUM),
            ),
        )
        assertEquals(
            LspCompletionItemKind.Class,
            LspCompletionItemKindProvider.kindOf(
                snapshotWithSymbolKind(CompletionSymbolKind.CLASS),
            ),
        )
        assertEquals(
            LspCompletionItemKind.Class,
            LspCompletionItemKindProvider.kindOf(
                snapshotWithSymbolKind(CompletionSymbolKind.TYPE_ALIAS),
            ),
        )
    }

    /**
     * 符号身份下，局部与类型参数各有固定类别。
     */
    @Test
    fun `local and type parameter symbols have dedicated kinds`() {
        assertEquals(
            LspCompletionItemKind.Variable,
            kindOfSymbol(CompletionItemKind.LOCAL),
        )
        assertEquals(
            LspCompletionItemKind.TypeParameter,
            kindOfSymbol(CompletionItemKind.TYPE_PARAMETER),
        )
    }

    /**
     * 成员族按签名形态分化为 Method / Field；顶层族分化为 Function / Variable。
     */
    @Test
    fun `member and top level symbols split by callable shape`() {
        listOf(
            CompletionItemKind.MEMBER,
            CompletionItemKind.STATIC_MEMBER,
            CompletionItemKind.EXTEND_MEMBER,
            CompletionItemKind.IMPORT_MEMBER,
        ).forEach { shape ->
            assertEquals(LspCompletionItemKind.Method, kindOfSymbol(shape, tailText = "(): Int64"), "可调用 $shape")
            assertEquals(LspCompletionItemKind.Field, kindOfSymbol(shape, tailText = ": Int64"), "值形态 $shape")
        }

        assertEquals(LspCompletionItemKind.Function, kindOfSymbol(CompletionItemKind.TOP_LEVEL, tailText = "(x: Int64)"))
        assertEquals(LspCompletionItemKind.Variable, kindOfSymbol(CompletionItemKind.TOP_LEVEL, tailText = ": Int64"))
        assertEquals(LspCompletionItemKind.Variable, kindOfSymbol(CompletionItemKind.TOP_LEVEL, tailText = ""))
    }

    /**
     * 枚举项即使以 `SYMBOL` 身份到达，也必须映射为 `EnumMember`，不受签名形态影响。
     */
    @Test
    fun `enum entry symbols map to enum member regardless of callable shape`() {
        assertEquals(
            LspCompletionItemKind.EnumMember,
            kindOfSymbol(CompletionItemKind.ENUM_ENTRY, tailText = ""),
        )
        assertEquals(
            LspCompletionItemKind.EnumMember,
            kindOfSymbol(CompletionItemKind.ENUM_ENTRY, tailText = "(payload: Int64)"),
        )
    }

    /**
     * 声明形态为枚举构造器时，即使候选形状是普通成员，也必须映射为 `EnumMember`。
     */
    @Test
    fun `enum constructor symbol kind overrides member shape`() {
        val snapshot =
            completionSnapshot(
                lookupString = "Fast",
                kind = CompletionItemKind.MEMBER,
                origin = CompletionOrigin.MEMBER,
                identityKind = CompletionIdentityKind.SYMBOL,
                tailText = "",
                typeText = "",
            ).apply {
                symbolKind = CompletionSymbolKind.ENUM_CONSTRUCTOR
            }.build()
        assertEquals(LspCompletionItemKind.EnumMember, LspCompletionItemKindProvider.kindOf(snapshot))
    }

    /**
     * 空签名按值处理：不是所有符号都可以调用。
     */
    @Test
    fun `empty tail text is never callable`() {
        assertEquals(LspCompletionItemKind.Field, kindOfSymbol(CompletionItemKind.MEMBER, tailText = ""))
        assertEquals(LspCompletionItemKind.Variable, kindOfSymbol(CompletionItemKind.TOP_LEVEL, tailText = ""))
    }

    /**
     * 符号身份遇到无法解释的形状时回落到 `Text`，不硬套函数或变量。
     */
    @Test
    fun `unexpected symbol shapes fall back to text`() {
        assertEquals(LspCompletionItemKind.Text, kindOfSymbol(CompletionItemKind.KEYWORD, tailText = "()"))
        assertEquals(LspCompletionItemKind.Text, kindOfSymbol(CompletionItemKind.PACKAGE, tailText = ""))
    }

    /**
     * 构造 `TYPE` 身份、指定声明形态的候选并取 LSP 类别。
     */
    private fun snapshotWithSymbolKind(symbolKind: CompletionSymbolKind): CompletionSnapshot =
        completionSnapshot(
            lookupString = "candidate",
            kind = CompletionItemKind.TOP_LEVEL,
            origin = CompletionOrigin.TOP_LEVEL,
            identityKind = CompletionIdentityKind.TYPE,
            tailText = "",
            typeText = "",
        ).apply {
            this.symbolKind = symbolKind
        }.build()

    /**
     * 按身份类别构造候选并取 LSP 类别。
     */
    private fun kindOf(identityKind: CompletionIdentityKind): LspCompletionItemKind =
        LspCompletionItemKindProvider.kindOf(snapshot(identityKind = identityKind))

    /**
     * 构造 `SYMBOL` 身份、指定形状与签名文本的候选并取 LSP 类别。
     */
    private fun kindOfSymbol(
        kind: CompletionItemKind,
        tailText: String = "",
    ): LspCompletionItemKind =
        LspCompletionItemKindProvider.kindOf(
            snapshot(identityKind = CompletionIdentityKind.SYMBOL, kind = kind, tailText = tailText),
        )

    /**
     * 构造候选快照。
     */
    private fun snapshot(
        identityKind: CompletionIdentityKind,
        kind: CompletionItemKind = CompletionItemKind.TOP_LEVEL,
        tailText: String = "",
    ): CompletionSnapshot =
        completionSnapshot(
            lookupString = "candidate",
            kind = kind,
            origin = CompletionOrigin.TOP_LEVEL,
            identityKind = identityKind,
            tailText = tailText,
            typeText = "",
        ).build()
}
