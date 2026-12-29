// K2: 'class C : Any' is deprecated.
@Deprecated("", level = DeprecationLevel.ERROR) class C { class N; companion object { val x = 1; fun f() = 1 } }
fun f() = C.f()
