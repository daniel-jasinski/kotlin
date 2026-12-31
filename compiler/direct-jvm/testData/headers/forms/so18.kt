package forms.so18
import kotlin.reflect.typeOf
class In<in T>
interface A
interface B
class Inv<T>
inline fun <reified K> select(x: K, y: K) = typeOf<K>()
fun test() { select(In<A?>(), In<B?>()); select(1, 2); select(In<Int>(), In<A>()); select(Inv<Int>(), Inv<Int>()); select(listOf(In<A>()), listOf(In<B>())) }
