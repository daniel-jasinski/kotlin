// K2: public-API inline function cannot access non-public-API property.
internal val x = 1
inline fun f() = object { fun r() { object { fun q() { class L { init { println(x) } } } } } }
