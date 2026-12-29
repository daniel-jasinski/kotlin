// K2: public-API inline function cannot access non-public-API constructor.
internal class C
inline fun box() = ::C.name
