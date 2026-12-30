package org.cangnova.cangjie.parsing

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.cangnova.cangjie.lexer.CjSingleValueToken
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNodeTypes
import java.util.Collections
import java.util.IdentityHashMap
import java.util.UUID

/**
 * 两个真实 parser 图的语法对应。匹配只能在已经匹配的实际父节点下发生；
 * 声明头和正文中的每个子节点分别验证，不把相同词元身份升级为声明或签名等价。
 */
class CjPsiGrammarCorrespondence internal constructor(
    /** 本次结构匹配实际读取的来源文件。 */
    val sourceFile: CjFile,
    /** 本次编译语境完整解析的目标文件。 */
    val targetFile: CjFile,
    context: CjParserSourceContext,
    lexicalInput: CjLexicalSourceInput,
    originSourceView: CjPsiSourceView,
) {
    private val targets = IdentityHashMap<ASTNode, ASTNode>()
    private val origins = IdentityHashMap<ASTNode, ASTNode>()

    init {
        // 两个真实 parser 图只在本次对应中共享完整语法键；子键用规范 ID 表示，避免重复递归比较子树。
        val signatures = GrammarSignaturePool()
        val source = GrammarCapture(sourceFile, context, lexicalInput, GrammarTreeRole.SOURCE, originSourceView, signatures).capture()
        val destination =
            GrammarCapture(
                targetFile,
                context,
                lexicalInput,
                GrammarTreeRole.COMPILED,
                originSourceView,
                signatures,
            ).capture()
        check(source.span == destination.span && source.kind == destination.kind)
        match(source, destination)
    }

    fun targetFor(element: PsiElement): PsiElement? = targets[element.node]?.psi

    fun originFor(element: PsiElement): PsiElement? = origins[element.node]?.psi

    /** 语法对应完成后不可变；不同 CFIR 产品登记来源时共享完整对应表，不再逐节点分配副本。 */
    private val originalElements: Map<PsiElement, PsiElement> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Collections.unmodifiableMap(
            IdentityHashMap<PsiElement, PsiElement>().apply {
                origins.forEach { (target, origin) -> put(target.psi, origin.psi) }
            },
        )
    }

    fun captureOriginalElements(): Map<PsiElement, PsiElement> = originalElements

    private fun match(
        source: GrammarNode,
        target: GrammarNode,
    ) {
        check(source.kind == target.kind && source.span == target.span)
        if (source.psiClass != target.psiClass) return
        targets[source.node] = target.node
        origins[target.node] = source.node
        val sourceChildren = source.semanticChildren
        val targetChildren = target.semanticChildren
        val size = sourceChildren.size
        if (size == 0 || targetChildren.isEmpty()) return
        if (size == 1 && targetChildren.size == 1) {
            val s = sourceChildren[0]
            val t = targetChildren[0]
            if (s.signature == t.signature) match(s, t)
            return
        }
        // 绝大多数非 CJMP 文件中两棵树的子节点签名完全一一对应；先走无 Map 分配的顺序快路径。
        if (size == targetChildren.size && allPositionallyMatchedAndUnique(sourceChildren, targetChildren)) {
            for (i in 0 until size) {
                match(sourceChildren[i], targetChildren[i])
            }
            return
        }
        val sources = sourceChildren.groupBy { it.signature }
        val destinations = targetChildren.groupBy { it.signature }
        for ((signature, candidates) in sources) {
            val successors = destinations[signature] ?: continue
            if (candidates.size == 1 && successors.size == 1) match(candidates.single(), successors.single())
        }
    }

    private fun allPositionallyMatchedAndUnique(
        sourceChildren: List<GrammarNode>,
        targetChildren: List<GrammarNode>,
    ): Boolean {
        val size = sourceChildren.size
        for (i in 0 until size) {
            if (sourceChildren[i].signature != targetChildren[i].signature) return false
        }
        if (size <= 4) {
            for (i in 0 until size) {
                val sig = sourceChildren[i].signature
                for (j in i + 1 until size) {
                    if (sig == sourceChildren[j].signature) return false
                }
            }
            return true
        }
        val seen = HashSet<Int>(size * 2)
        for (i in 0 until size) {
            if (!seen.add(sourceChildren[i].signature)) return false
        }
        return true
    }
}

private data class TokenPosition(
    val ordinal: Int,
    val codeUnit: Int,
)

private data class TokenSpan(
    val start: TokenPosition,
    val end: TokenPosition,
)

private data class OwnerGrammar(
    val token: CjSourceTokenId,
    val kind: CjmpModifierDeclarationKind,
    val scope: CjScopeKind,
    val parameterProjection: CjVariadicParameterRules.Result?,
)

private data class GrammarSignature(
    val kind: IElementType,
    val span: TokenSpan,
    val owner: OwnerGrammar?,
    val children: List<Int>,
)

/** 完整字段的 HashMap 相等性消解碰撞；ID 仅属于同次双树捕获，不能跨产品或按 hash 匹配。 */
private class GrammarSignaturePool {
    private val identities = HashMap<GrammarSignature, Int>()

    fun intern(signature: GrammarSignature): Int = identities.getOrPut(signature) { identities.size }
}

private class GrammarNode(
    val node: ASTNode,
    val kind: IElementType,
    rawSpan: TokenSpan,
    val owner: OwnerGrammar?,
    children: List<GrammarNode>,
    signatures: GrammarSignaturePool,
) {
    val psiClass: Class<out PsiElement> = node.psi.javaClass
    private val errorWrapper = node.psi is PsiErrorElement
    val semanticChildren: List<GrammarNode>

    /**
     * 逐叶输入验证仍消费全部 trivia。签名区间由本树实际非空语法子节点确定，
     * 零宽诊断前的空白在 SDK 中改变父归属时，不改变声明头或正文的语法身份。
     */
    val span: TokenSpan
    val signature: Int

    init {
        if (children.isEmpty()) {
            semanticChildren = emptyList()
            span = rawSpan
            signature = signatures.intern(GrammarSignature(kind, span, owner, emptyList()))
        } else {
            val collected = ArrayList<GrammarNode>(children.size)
            for (i in children.indices) {
                val child = children[i]
                if (child.errorWrapper && child.semanticChildren.isNotEmpty()) {
                    collected.addAll(child.semanticChildren)
                } else if (child.errorWrapper && child.span.start == child.span.end) {
                    // skip empty error wrapper
                } else if (child.kind in CjTokens.ALL_WHITESPACE_TOKENS || child.kind in CjTokens.COMMENTS) {
                    // skip trivia
                } else {
                    collected.add(child)
                }
            }
            semanticChildren = if (collected.isEmpty()) emptyList() else collected
            var firstNonEmpty: TokenSpan? = null
            var lastNonEmpty: TokenSpan? = null
            for (i in semanticChildren.indices) {
                val childSpan = semanticChildren[i].span
                if (childSpan.start != childSpan.end) {
                    if (firstNonEmpty == null) firstNonEmpty = childSpan
                    lastNonEmpty = childSpan
                }
            }
            span = if (firstNonEmpty == null) rawSpan else TokenSpan(firstNonEmpty.start, lastNonEmpty!!.end)
            val childSignatures =
                if (kind in BODY_CONTAINERS || semanticChildren.isEmpty()) {
                    emptyList()
                } else {
                    ArrayList<Int>(semanticChildren.size).apply {
                        for (i in semanticChildren.indices) add(semanticChildren[i].signature)
                    }
                }
            // 来源块可由独立 factory/fragment 生产后插入另一真实父节点；历史 entry context 不成为
            // 当前文法身份。两树仍在已匹配父节点下逐叶核验，owner/projection 保持；目标语义由完整新产品证明。
            signature = signatures.intern(GrammarSignature(kind, span, owner, childSignatures))
        }
    }
}

/** 词元位置来自实际 AST 叶的顺序消费；它是本树的来源校验，不是另一树的 owner 查找表。 */
private class GrammarCapture(
    private val file: CjFile,
    private val context: CjParserSourceContext,
    private val input: CjLexicalSourceInput,
    private val role: GrammarTreeRole,
    private val sourceView: CjPsiSourceView,
    private val signatures: GrammarSignaturePool,
) {
    private var cursor = context.inputStart
    private var ordinal = input.boundaryAt(context.inputStart)
    private val starts = IdentityHashMap<ASTNode, TokenPosition>()
    private val sourceRegions: Map<UUID, CjmpParsedRoleRegion> =
        if (role == GrammarTreeRole.SOURCE) collectSourceRegions() else emptyMap()

    fun capture(): GrammarNode {
        sourceView.requireCurrent()
        context.requireInput(file.node.chars)
        if (role == GrammarTreeRole.COMPILED) check(file.parsedRoleRegion?.lexicalInput === input)
        else check(sourceView.lexicalInput === input && sourceView.sourceContext == context)
        val result = node(file.node)
        check(cursor == context.inputEnd && ordinal == input.boundaryAt(context.inputEnd))
        sourceView.requireCurrent()
        return result
    }

    private fun position(): TokenPosition {
        while (ordinal < input.tokens.size && input.tokens[ordinal].endOffset <= cursor) ordinal++
        val offset = if (ordinal == input.tokens.size) 0 else cursor - input.tokens[ordinal].startOffset
        check(offset >= 0)
        return TokenPosition(ordinal, offset)
    }

    private fun node(actual: ASTNode): GrammarNode {
        val start = position()
        starts[actual] = start
        val beginning = cursor
        // The outer lexer owns a complete comment token. CDoc can independently parse its contents.
        var child = if (actual.elementType in CjTokens.COMMENTS) null else actual.firstChildNode
        val children: List<GrammarNode>
        if (child == null) {
            val chars = actual.chars
            val length = chars.length
            check(
                cursor + length <= context.inputEnd &&
                    regionMatchesCharSequence(input.source.text, cursor, chars, length),
            ) {
                "A grammar leaf must consume its actual frozen source text."
            }
            cursor += length
            children = emptyList()
        } else {
            val list = ArrayList<GrammarNode>()
            while (child != null) {
                list += node(child)
                child = child.treeNext
            }
            children = list
        }
        val end = position()
        check(cursor - beginning == actual.textLength)
        if (children.isEmpty() && actual.textLength != 0) requireLeafKind(actual, start, end)
        val binding = actual.declarationModifierBindingForOwnerOrNull()
        val owner =
            binding?.let { binding ->
                val it = binding.modifiers
                if (role == GrammarTreeRole.COMPILED) {
                    check(actual.declarationModifiersFromActualRegion(file) === it)
                } else {
                    requireSourceModifierProducer(binding)
                }
                val parameterLists = children.filter { child -> child.kind == CjNodeTypes.VALUE_PARAMETER_LIST }
                val parameters =
                    parameterLists.flatMap { list ->
                        val owner = list.node
                        generateSequence(owner.firstChildNode) { child -> child.treeNext }
                            .filter { child -> child.elementType == CjNodeTypes.VALUE_PARAMETER }
                            .map { child -> child.findChildByType(CjTokens.ELLIPSIS) != null }
                            .toList()
                    }
                val projection =
                    if (parameterLists.isEmpty()) {
                        null
                    } else {
                        CjVariadicParameterRules.select(
                            it.declarationKind,
                            parameterLists.size,
                            it.hasModifier(CjModifierKind.FOREIGN),
                            parameters,
                        )
                    }
                // 两棵真实树都消费本代冻结输入；历史keyword origin只证明源载体，不成为新输入的词元ID。
                val carrierStart = checkNotNull(starts[binding.carrier])
                check(carrierStart.codeUnit == 0)
                val token = input.tokens[carrierStart.ordinal]
                check(input.matchesParserKind(token, binding.carrier.elementType))
                OwnerGrammar(token.id, it.declarationKind, it.scope, projection)
            }
        return GrammarNode(actual, actual.elementType, TokenSpan(start, end), owner, children, signatures)
    }

    /**
     * 来源树可以是混合代次；仅按真实native载体的producer身份收集来源证明。
     * 历史文件producer和已展开子根均保留原对象，不重放角色、不构造新的完整文件结果。
     */
    private fun collectSourceRegions(): Map<UUID, CjmpParsedRoleRegion> {
        val regions = linkedMapOf<UUID, CjmpParsedRoleRegion>()
        fun register(region: CjmpParsedRoleRegion) {
            val previous = regions.putIfAbsent(region.rootIdentity, region)
            check(previous == null || previous === region) { "One native producer identity must retain one frozen region." }
        }
        register(checkNotNull(file.getCopyableUserData(PUBLISHED_FILE_RESULT_KEY)?.roleRegion))
        fun visit(node: ASTNode) {
            node.getCopyableUserData(PARSED_ROLE_REGION_KEY)?.let(::register)
            node.getCopyableUserData(CARRIER_ROLE_REGION_KEY)?.let(::register)
            var child = node.firstChildNode
            while (child != null) {
                visit(child)
                child = child.treeNext
            }
        }
        visit(file.node)
        return regions
    }

    /** 旧来源属性只按原producer、原词元对象和真实载体拼写验证，不授予当前编译语境的属性。 */
    private fun requireSourceModifierProducer(binding: CjDeclarationModifierBinding) {
        val region = checkNotNull(sourceRegions[binding.carrier.getCopyableUserData(PARSER_SOURCE_ROOT_KEY)])
        val modifiers = binding.modifiers
        check(region.containsDeclarationModifiers(modifiers))
        val tokenId = checkNotNull(binding.carrier.parsedSourceTokenOrNull())
        check(tokenId === modifiers.sourceToken && region.lexicalInput.contains(tokenId))
        val token = region.lexicalInput.tokens[tokenId.ordinal]
        check(token.id === tokenId && region.lexicalInput.matchesParserKind(token, binding.carrier.elementType))
        check(region.lexicalInput.source.text.substring(token.startOffset, token.endOffset) == binding.carrier.chars.toString())
    }

    private fun requireLeafKind(node: ASTNode, start: TokenPosition, end: TokenPosition) {
        val last = end.ordinal + if (end.codeUnit == 0) 0 else 1
        val tokens = input.tokens.subList(start.ordinal, last)
        val kind = node.elementType
        if (kind == TokenType.WHITE_SPACE || kind == CjTokens.NL) {
            check(tokens.all { it.type in CjTokens.ALL_WHITESPACE_TOKENS })
        } else if (kind in CjTokens.COMMENTS) {
            check(tokens.all { it.type in CjTokens.COMMENTS })
        } else if (kind == CjTokens.IDENTIFIER) {
            check(tokens.size == 1 && input.matchesParserKind(tokens.single(), kind))
        } else if (tokens.size == 1 && input.matchesParserKind(tokens.single(), kind)) {
            return
        } else if (kind is CjSingleValueToken) {
            check(charsEqualsString(node.chars, kind.value))
        }
        // 原生文法也会折叠多词元的 grammar 节点；类型与完整子结构继续参与两树匹配。
    }
}

private fun regionMatchesCharSequence(
    source: String,
    offset: Int,
    target: CharSequence,
    length: Int,
): Boolean {
    for (i in 0 until length) {
        if (source[offset + i] != target[i]) return false
    }
    return true
}

private fun charsEqualsString(
    chars: CharSequence,
    expected: String,
): Boolean {
    val length = expected.length
    if (chars.length != length) return false
    for (i in 0 until length) {
        if (chars[i] != expected[i]) return false
    }
    return true
}

/** 来源语法用于导航证明；目标语法必须由本代完整parser产品证明。 */
private enum class GrammarTreeRole { SOURCE, COMPILED }

/** 这些真实文法容器的头部归其实际父 owner；内部声明/表达式仍逐个完整匹配。 */
private val BODY_CONTAINERS: Set<IElementType> = setOf(
    CjNodeTypes.CLASS_BODY, CjNodeTypes.INTERFACE_BODY, CjNodeTypes.ENUM_BODY,
    CjNodeTypes.PROPERTY_BODY, CjNodeTypes.FOREIGN_BODY, CjNodeTypes.BLOCK, CjNodeTypes.CASE_BLOCK,
)
