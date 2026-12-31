package forms.ng2
fun <T, A : T, B : T> f(a: A, b: B) = listOf(a, b)
fun <T, A : T, B : T> g(a: A, b: B?) = listOf(a, b)
fun <T : Any, A : T, B : T> h(a: A, b: B) = listOf(a, b)
fun <T : Any, A : T, B : T> i(a: A, b: B?, c: Boolean) = if (c) a else b
fun <T, A : T, B : T> j(a: A, b: B, c: Boolean) = if (c) a else b
