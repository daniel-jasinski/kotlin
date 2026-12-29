// K2: property delegate must have a 'getValue(J, KProperty1<J, List<??? (Unknown type for type parameter T)>>)' method. None of the following f...
import kotlin.reflect.KProperty
class D<T> { operator fun getValue(t: Any?, p: KProperty<*>): List<T> = TODO() }
class J { val b by D() }
