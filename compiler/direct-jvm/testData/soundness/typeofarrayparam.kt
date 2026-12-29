// K2: cannot use 'T' as reified type parameter, since the array type parameter is not reified.
import kotlin.reflect.*
fun <T> f() = typeOf<Array<T>>()
