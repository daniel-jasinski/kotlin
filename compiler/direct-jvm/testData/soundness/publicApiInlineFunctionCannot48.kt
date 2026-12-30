// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.getValue(t: Any?, p: kotlin.reflect.KProperty<*>) = 1
 inline fun test(p: String): Int { val x by p; return x } }
