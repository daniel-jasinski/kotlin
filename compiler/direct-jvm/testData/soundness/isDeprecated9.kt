// K2: 'object O : Any' is deprecated.
import O.x
@Deprecated("", level = DeprecationLevel.ERROR) object O { val x = 1 }
fun f() = 1
