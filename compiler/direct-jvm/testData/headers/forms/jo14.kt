package forms.jo14
interface LE<in I>; class Q { fun a() = 1 }; class R { fun b() = 1 }
fun <T> LE<T>.g(f: T.() -> Unit) = f
fun h(a: LE<Q>, b: LE<R>) = listOf(a, b)[0].g { a(); b() }
