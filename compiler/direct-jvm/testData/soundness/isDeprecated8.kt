// K2: 'class C : Any' is deprecated.
import C.Companion.x
@Deprecated("", level = DeprecationLevel.ERROR) class C { companion object { val x = 1 } }
fun f() = 1
