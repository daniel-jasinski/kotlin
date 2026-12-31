// K2: type checking has run into a recursive problem. Easiest workaround: specify the types of your declarations ex
@file:JvmMultifileClass
@file:JvmName("F")
import kotlin.reflect.jvm.*
import kotlin.reflect.typeOf
private const val z = 1
val r = ::z
val r2 = ::r2
fun <T> t() = typeOf<List<T>>()
private fun u() = 1
val q = ::u
