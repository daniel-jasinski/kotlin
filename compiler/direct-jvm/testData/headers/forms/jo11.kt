package forms.jo11
interface LE<in I>
fun <T> h(a: LE<T>, b: LE<String>) = listOf(a, b)
fun <T : CharSequence> i(a: LE<T>, b: LE<CharSequence>) = listOf(a, b)
