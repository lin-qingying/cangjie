// LANGUAGE_VERSION: 1.1.3
// RUN_PIPELINE_TILL: FRONTEND
// 外层 A -> X、B -> Y 与方法 P -> R、Q -> S 必须共同参与两组约束替换。
// MODULE: common
// CJMP_MODE: COMMON
// FILE: common.cj
package e8_two_outer_constraints

public interface Rel<T> {}

public common class Box<A, B> {
    public common init() {}
    public common func apply<P, Q>(first: P, second: Q): Unit where P <: Rel<A>, Q <: Rel<B>
}

// MODULE: specific()()(common)
// CJMP_MODE: SPECIFIC
// FILE: specific.cj
package e8_two_outer_constraints

public specific class Box<X, Y> {
    public specific func apply<R, S>(first: R, second: S): Unit where R <: Rel<X>, S <: Rel<Y> {}
}
