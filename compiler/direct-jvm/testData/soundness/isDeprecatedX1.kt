// K2: 'typealias A = String' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) typealias A = String
fun f(a: A) = a
