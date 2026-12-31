package forms.ns2
class V<I>(val e: Q<I>)
class Q<T>(val e: T)
fun <I> f(v: List<V<I>>, e: Q<I>) = v.filterNot { it == e }
