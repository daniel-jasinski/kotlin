// K2: public-API inline function cannot access non-public-API property.
internal val x = 1
inline fun f(): Any = object { val g by lazy { x } }
