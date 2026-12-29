// K2: 'class C : Any' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) class C
fun f(c: C?) = 1
