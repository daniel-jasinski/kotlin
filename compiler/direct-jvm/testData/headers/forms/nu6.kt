package forms.nu6
class Cx; class H
typealias VT<V> = Cx.(String) -> V
typealias VS<V, E> = Cx.(List<V>) -> E
class I<A, E, V>(val v: (String) -> List<String>, val t: VT<V>, val e: VS<V, E>, val a: VS<E, A>)
fun <E> de(): VS<E, E> = { it.single() }
fun <E> da(): VS<E, E?> = { it.lastOrNull() }
fun o(): I<String?, String, String> = I(v = ::listOf, t = { it }, e = de(), a = da())
