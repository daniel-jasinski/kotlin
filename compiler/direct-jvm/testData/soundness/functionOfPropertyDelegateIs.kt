// K2: function 'getValue' of property delegate is expected to return 'T (of val <T> List<T>.b)', but returns 'Int'.
import kotlin.reflect.KProperty
class D { operator fun getValue(t: Any?, p: KProperty<*>): Int = 1 }
val <T> List<T>.a: Int by D()
val <T> List<T>.b: T by D()
