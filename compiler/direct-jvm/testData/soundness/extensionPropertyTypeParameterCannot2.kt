// K2: extension property type parameter 'T' cannot be used in delegates. See https://youtrack.jetbrains.com/issue/KT-24643
import kotlin.reflect.KProperty
class D<T>(val x: T) { operator fun getValue(t: T, p: KProperty<*>): T = x }
val <T> List<T>.b: List<T> by D(emptyList())
