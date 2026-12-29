// K2: public-API inline function cannot access non-public-API function.
open class S { internal fun nl() { }; protected inline fun lst(body: () -> Unit) { nl() } }
