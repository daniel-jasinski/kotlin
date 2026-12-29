// K2: function 'getValue' of property delegate is expected to return '() -> String', but returns '(() -> String)?'.
class D<T>
operator fun <T> D<T>.getValue(t: Any?, p: kotlin.reflect.KProperty<*>): T? = null
fun <T> c(f: () -> T): D<T> = D()
fun f() { val b: () -> String by c { { "s" } } }
