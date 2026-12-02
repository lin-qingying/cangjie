// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


import std.ast.*

main() {
    let aa = [quote(let a <- 1), quote(let 1|2|3 <- b), quote(let Some(a) | None <- None)]
    for (b in aa) {
        let input = LetPatternExpr(b)
        input.toTokens()
    }
}
