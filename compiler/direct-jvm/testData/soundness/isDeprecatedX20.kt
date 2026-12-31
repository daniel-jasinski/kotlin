// K2: 'var a: Int' is deprecated. x.
class C(@Deprecated("x", level = DeprecationLevel.ERROR) var a: Int = 1) { init { a = 2 } }
