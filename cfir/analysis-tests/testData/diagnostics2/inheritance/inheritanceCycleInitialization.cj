// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
// 继承环保留递归构造诊断，字段初始化分析不能递归完成环上的父类。

open <!INHERITANCE_CYCLE!>class <!RECURSIVE_CONSTRUCTOR_CALL!>IgCaoSub<!><!> <: IgCaoAlias {}
type IgCaoAlias = IgCaoSub

// 断环后的接口仍保持接口身份，不向 extend 派生 EXTEND_NOT_INTERFACE。
struct IgCycleTarget {}
<!INHERITANCE_CYCLE!>interface IgCycleI<!> <: IgCycleJ {}
interface IgCycleJ <: IgCycleI {}
extend IgCycleTarget <: IgCycleI {}
