// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A0 {
    @A0[12]
    public const init() {}
    @A0[r'a', 1.2]
    public const init(p0: Int64) {}
    @A0[(), 2.3, r'b']
    public const init(p0: Rune, p1: Float32) {}
    public const init(
        p0: Unit,
        p1: Float64,
        @A0 p2: Rune
    ) {}
}

main() {}
