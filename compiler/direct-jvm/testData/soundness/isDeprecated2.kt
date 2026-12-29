// K2: 'class C : Any' is deprecated.
@Deprecated("", level = DeprecationLevel.ERROR) class C { class N { class M } }
fun f() = C.N.M()
