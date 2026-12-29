// K2: 'class C : Any' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.HIDDEN) class C
fun f(c: C?) = 1
