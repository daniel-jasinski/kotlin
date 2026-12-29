// K2: cannot use 'T' as reified type parameter. Use a class instead.
import kotlin.reflect.typeOf
fun <T> f() = typeOf<T>()
