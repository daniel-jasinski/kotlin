// K2: 'var x: Int' is deprecated.
class P { var x: Int = 1
 @Deprecated("", level = DeprecationLevel.ERROR) set }
fun f(p: P) { p.x = 1 }
