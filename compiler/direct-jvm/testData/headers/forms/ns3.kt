package forms.ns3
sealed class C<I> { abstract val e: Q<I>; data class V<I>(override val e: Q<I>) : C<I>() }
class Q<T>(val e: T)
fun <I> f(v: List<C.V<I>>, e: Q<I>) = v.filterNot { it == e }
