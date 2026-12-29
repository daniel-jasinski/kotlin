// K2: type 'I<out Int, V>' has no method 'getValue(S, KProperty1<S, V>)', so it cannot serve as a delegate.
import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
operator fun <S1, V1> I<S1, V1>.getValue(o: S, desc: KProperty<*>): V1 = V(1) as V1
fun <T> c(t: T): I<out T, V> = I<T, V>()
class S { val x: V by c(1) }
fun box() = if (S().x.v == 1) "OK" else "no"
