// K2: 'typealias T = Int' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) typealias T = Int
fun f(t: T) = 1
