package forms.u_init2
fun <R> g(x: R?): MutableList<R> = TODO()
fun <T> id(x: T): T = x
fun f(a: String?) { val l = g(id(a)); val m: MutableList<String> = l }
fun h(a: String?) = g(id(a))
fun <A> i(a: A) = g(id(a))
