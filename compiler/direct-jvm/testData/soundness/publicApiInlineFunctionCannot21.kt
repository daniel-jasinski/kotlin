// K2: public-API inline function cannot access non-public-API constructor.
class C internal constructor() { fun f() {} }
inline fun box() = ::C.name
