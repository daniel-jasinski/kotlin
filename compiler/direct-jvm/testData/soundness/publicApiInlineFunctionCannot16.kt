// K2: public-API inline function cannot access non-public-API function.
private fun id(x: String) = x
inline fun box() = ::id.let { it("K") }
