// K2: public-API inline function cannot access non-public-API inline function as it could transitively access non-p
private inline fun rd(c: () -> Unit) { c() }
inline fun ev() { rd { } }
