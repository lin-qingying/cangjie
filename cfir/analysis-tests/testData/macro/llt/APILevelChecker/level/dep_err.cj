// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


package dep

import <!UNRESOLVED_IMPORT!>ohos<!>.labels.*

@!APILevel[since: "9"]
public func f9(): Unit {
    f11() // error
    f0() // ok
}

@!APILevel[since: "11"]
public func f11(): Unit {
    f9() // ok
    f0() // ok
}

// 没写，相当于 @!APILevel[since: "0"]
public func f0(): Unit {
    f9() // error
    f11() // error
}
