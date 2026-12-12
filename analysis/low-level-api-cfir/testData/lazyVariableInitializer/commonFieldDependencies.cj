// CJMP_MODE: COMMON

package lazy_variable_initializer

public common class Holder {
    public common let source: Int64 = 1
    public let dependent: Int64 = source
    public let untouched: Int64 = 2
    public common init()
}
