// K2: public-API inline function cannot access non-public-API inline function as it could transitively access non-p
open class C { private inline fun <T> a(b: () -> T): T = b(); protected inline fun <T> c(b: () -> T): T = a(b) }
