// K2: public-API inline function cannot access non-public-API function.
private fun p() {}
inline fun q() { p() }
