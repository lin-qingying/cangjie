// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
// FILE: lib.cj
package sample.lib

public type RemoteAlias = Int64

public func echo(value: RemoteAlias): RemoteAlias {
    return value
}

// FILE: main.cj
package sample.consumer

import sample.lib.RemoteAlias
import sample.lib.echo

func useAlias(value: RemoteAlias): RemoteAlias {
    return echo(value)
}
