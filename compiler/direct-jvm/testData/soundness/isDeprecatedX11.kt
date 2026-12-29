// K2: 'object O : Any' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) object O
fun f() = O.hashCode()
