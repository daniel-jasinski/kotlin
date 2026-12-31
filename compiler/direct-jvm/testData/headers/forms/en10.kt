package forms.en10
fun <A : Comparable<A>> g(x: List<A>) = listOf(x)
fun <B> h(vararg x: List<B>) = x[0]
fun <C : Comparable<C>> w() = h(g(emptyList<C>()))
fun <C : Comparable<C>> v() = h(*arrayOf(g(emptyList<C>())))
