// K2: return type mismatch: expected 'String', actual 'Unit'.
class D<T>
operator fun <T> D<T>.getValue(t: Any?, p: kotlin.reflect.KProperty<*>): T = TODO()
fun <T> c(f: () -> T): D<T> = D()
fun f() { val b: () -> String by c { return@c { Unit } } }
