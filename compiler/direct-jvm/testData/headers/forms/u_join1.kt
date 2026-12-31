package forms.u_join1
interface LE<I>
fun a(a: LE<*>?, b: LE<*>?) = a ?: b
fun b(a: LE<*>?, b: LE<*>?) = listOf(a, b)
fun <R> g(x: R?, y: R?): R = TODO()
fun c(a: LE<*>?, b: LE<*>?) = g(a, b)
fun d(a: LE<*>, b: LE<*>?) = g(a, b)
fun e(a: LE<*>, b: LE<*>?) = java.util.Arrays.asList(a, b)
fun f(a: Class<*>, b: Class<*>) = java.util.Arrays.asList(a, b)
fun h(a: LE<*>, c: Boolean) = when { c -> a; else -> null }
