// K2: 'typealias A = String' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.HIDDEN) typealias A = String
fun f(a: A) = a
