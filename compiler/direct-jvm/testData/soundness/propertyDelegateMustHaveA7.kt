// K2: property delegate must have a 'getValue(S, KMutableProperty1<S, V>)' method. None of the following functions is applicable
import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
operator fun <S1, V1> I<S1, V1>.getValue(o: S, desc: KProperty<*>): V1 = TODO()
operator fun <S2, V2> I<S2, V2>.setValue(o: S, desc: KProperty<*>, value: V2) {}
fun <T, K> c(g: (T) -> K): I<out T, K> = TODO()
class S { var x: V by c(::V) }
