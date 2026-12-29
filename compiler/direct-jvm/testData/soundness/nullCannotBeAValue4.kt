// K2: null cannot be a value of a non-null type 'String'.
class D<T>
operator fun <T> D<T>.getValue(t: Any?, p: kotlin.reflect.KProperty<*>): T = TODO()
fun <T> c(f: () -> T): D<T> = D()
class E { val b: () -> String by c { return@c { null } } }
