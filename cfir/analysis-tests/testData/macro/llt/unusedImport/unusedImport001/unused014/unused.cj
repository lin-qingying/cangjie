// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// FILE: macro.cj
macro package macro_definition

import std.ast.*
public macro ModifyFunc(input: Tokens): Tokens {
    return input
}



// FILE: unused.cj
import macro_definition

@macro_definition.ModifyFunc func testA() {
}
main() {}


