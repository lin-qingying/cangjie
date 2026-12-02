// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
import std.deriving.Derive
@Derive[Equatable]
class A{
    var a = 1
    init(temp:Int64){
        a = temp
    }
}

main() {
}


