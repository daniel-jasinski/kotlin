// K2: 'var x: Int' is deprecated.
class P { @set:Deprecated("", level = DeprecationLevel.ERROR) var x: Int = 1 }
fun f(p: P) { p.x = 1 }
