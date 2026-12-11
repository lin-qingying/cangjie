// LANGUAGE_VERSION: 1.1.3
// RUN_PIPELINE_TILL: FRONTEND
// 完整映射后首参数约束相同；仅第二参数以 Rel<X> 替换 Rel<Y>，诊断必须保持 own index=1。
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
    public specific func apply<R, S>(first: R, second: S): Unit where R <: Rel<X>, <!GENERIC_CONSTRAINT_NOT_LOOSER!>S <: Rel<X><!> {}
}
