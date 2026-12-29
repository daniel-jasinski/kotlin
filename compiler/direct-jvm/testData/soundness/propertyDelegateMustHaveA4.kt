// K2: property delegate must have a 'getValue(C, KProperty1<C, ??? (Unknown type for type parameter T)>)' method. None of the following functio...
class P<T> { operator fun provideDelegate(t: Any?, p: kotlin.reflect.KProperty<*>): Lazy<T> = TODO() }
fun <T> p(): P<T> = P()
class C { val a by p() }
