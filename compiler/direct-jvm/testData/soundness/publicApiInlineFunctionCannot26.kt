// K2: public-API inline function cannot access non-public-API object.
private class P { companion object { fun f() = 1 } }
inline fun q() = P.f()
