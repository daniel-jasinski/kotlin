package forms.ng5
fun <T : CharSequence> f(a: Map<out T, T>, b: Map<out T, T>) = a.keys + b.keys
fun <T : CharSequence> g(a: Map<out T, T>, b: Map<out T, T>) = listOf(a.entries.first(), b.entries.last())
fun <T, C : Collection<T>> g2(a: C, b: C, c: Boolean) = if (c) a else b
fun <T, C : Collection<T>, D : C> g3(a: C, b: D, c: Boolean) = if (c) a else b
