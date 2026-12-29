// K2: 'fun g(): Int' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) fun g() = 1
fun f() = g()
