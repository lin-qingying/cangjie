// API_LEVEL: 11

// FILE: apiLevelAnnotation.cj
package ohos.labels

@Annotation
public class APILevel {
    public let since: String
    public const init(since!: String) {
        this.since = since
    }
}

// FILE: importall.cj

import std.argopt.*
import ohos.labels.APILevel
import <!UNUSED_IMPORT!>std.ast.*<!>
import <!UNUSED_IMPORT!>std.binary.*<!>
import <!UNUSED_IMPORT!>std.collection.*<!>
import <!UNUSED_IMPORT!>std.collection.concurrent.*<!>
import <!UNUSED_IMPORT!>std.console.*<!>
import <!UNUSED_IMPORT!>std.convert.*<!>
import <!UNUSED_IMPORT!>std.core.*<!>
import <!UNUSED_IMPORT!>std.crypto.cipher.*<!>
import <!UNUSED_IMPORT!>std.crypto.digest.*<!>
import <!UNUSED_IMPORT!>std.database.sql.*<!>
import <!UNUSED_IMPORT!>std.deriving.*<!>
import <!UNUSED_IMPORT!>std.env.*<!>
import <!UNUSED_IMPORT!>std.fs.*<!>
import <!UNUSED_IMPORT!>std.io.*<!>
import <!UNUSED_IMPORT!>std.math.*<!>
import <!UNUSED_IMPORT!>std.math.numeric.*<!>
import <!UNUSED_IMPORT!>std.net.*<!>
import <!UNUSED_IMPORT!>std.objectpool.*<!>
import <!UNUSED_IMPORT!>std.overflow.*<!>
import <!UNUSED_IMPORT!>std.posix.*<!>
import <!UNUSED_IMPORT!>std.process.*<!>
import <!UNUSED_IMPORT!>std.random.*<!>
import <!UNUSED_IMPORT!>std.ref.*<!>
import <!UNUSED_IMPORT!>std.reflect.*<!>
import <!UNUSED_IMPORT!>std.regex.*<!>
import <!UNUSED_IMPORT!>std.runtime.*<!>
import <!UNUSED_IMPORT!>std.sort.*<!>
import <!UNUSED_IMPORT!>std.sync.*<!>
import <!UNUSED_IMPORT!>std.time.*<!>
import <!UNUSED_IMPORT!>std.unicode.*<!>
import <!UNUSED_IMPORT!>std.unittest.*<!>
import <!UNUSED_IMPORT!>std.unittest.common.*<!>
import <!UNUSED_IMPORT!>std.unittest.diff.*<!>
import <!UNUSED_IMPORT!>std.unittest.mock.*<!>
import <!UNUSED_IMPORT!>std.unittest.mock.mockmacro.*<!>
import <!UNUSED_IMPORT!>std.unittest.prop_test.*<!>
import <!UNUSED_IMPORT!>std.unittest.testmacro.*<!>

// SDK 的 ArgOpt 只按当前实际 CJO 的元数据检查；平台 level 使用自足的真实源码声明。
@!APILevel[since: "11"]
func currentApi(): Unit {}

@!APILevel[since: "12"]
func futureApi(): Unit {}

main() {
    <!DEPRECATED_WARNING!>ArgOpt<!>()
    currentApi()
    <!APILEVEL_REF_HIGHER!>futureApi()<!>
    0
}
