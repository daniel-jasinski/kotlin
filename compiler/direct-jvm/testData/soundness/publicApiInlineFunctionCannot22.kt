// K2: public-API inline function cannot access non-public-API function.
private class P { fun f() = 1 }
private fun mk() = P()
inline fun t() = mk().f()
