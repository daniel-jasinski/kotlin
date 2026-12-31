package forms.ng4
fun <T, U : T, A : U, B : U> f(a: A, b: B) = listOf(a, b)
fun <T, A : T, B : T> g(a: A?, b: B) = a ?: b
fun <T, A : T, B : T> h(a: A & Any, b: B & Any) = listOf(a, b)
fun <T, A : T, B : T> i(a: List<A>, b: List<B>) = listOf(a, b)
fun <T, A : T, B : T> j(a: Array<A>, b: Array<B>) = listOf(a, b)
fun <T, A : T, B : T> k(a: MutableList<A>, b: MutableList<B>) = listOf(a, b)
