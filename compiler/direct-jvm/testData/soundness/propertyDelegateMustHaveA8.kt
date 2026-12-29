// K2: property delegate must have a 'getValue(S, KProperty1<S, V>)' method. None of the following functions is applicable
import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
operator fun <S1, V1> I<S1, V1>.getValue(o: S, desc: KProperty<*>): V1 = V(1) as V1
fun <T, K> c(g: (T) -> K): I<out T, K> = I<T, K>()
class S { val x: V by c(::V) }
fun box() = if (S().x.v == 1) "OK" else "no"
