package forms.ns1
import kotlin.annotation.AnnotationTarget.*
@Target(TYPE) annotation class RV
data class S<T>(val v: @RV List<List<T>> = emptyList(), val q: Int)
class Q<T>(val e: T)
fun <I> S<I>.r(e: Q<I>) = copy(v = v.filterNot { it == e })
