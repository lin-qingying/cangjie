// UNUSED_IMPORT：导入真实存在的声明，但使用点不引用它。
// FILE: library.cj
package quickfix.library

public class Item {}

// FILE: main.cj
package quickfix.p1

import quickfix.library.Item

func sample(): Unit {}
