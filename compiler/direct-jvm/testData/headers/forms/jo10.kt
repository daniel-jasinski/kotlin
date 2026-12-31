package forms.jo10
interface LE<I>
fun h(a: LE<String>, b: LE<CharSequence>) = listOf(a, b)
fun i(a: LE<in String>, b: LE<CharSequence>) = listOf(a, b)
fun j(a: LE<in String>, b: LE<in CharSequence>) = listOf(a, b)
fun k(a: LE<out String>, b: LE<in CharSequence>) = listOf(a, b)
