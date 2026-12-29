// K2: 'class C : Any' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) class C { companion object { val x = 1 } }
fun f() = C.x
