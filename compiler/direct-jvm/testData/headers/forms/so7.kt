package forms.so7
import kotlin.reflect.typeOf
class In<in T>
interface A
interface B
inline fun <reified K> select(x: K, y: K) = typeOf<K>()
fun test() { select(In<A>(), In<B>()) }
