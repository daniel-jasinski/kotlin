// K2: 'class C : Any' is deprecated.
import C.N
@Deprecated("", level = DeprecationLevel.ERROR) class C { class N }
fun f() = 1
