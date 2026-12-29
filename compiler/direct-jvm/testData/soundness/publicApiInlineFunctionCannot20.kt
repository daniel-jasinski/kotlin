// K2: public-API inline function cannot access non-public-API function.
class C { private fun f() {}
 inline fun box() = C::f.name }
