package forms.jo13
interface LE<in I>; class Q
fun h(a: LE<Runnable>, b: LE<CharSequence>) = listOf(a, b)
fun i(a: LE<Q>, b: LE<CharSequence>) = listOf(a, b)
fun g(a: LE<Q>, b: LE<String>) = listOf(a, b)
fun j(a: Comparator<String>, b: Comparator<CharSequence>) = listOf(a, b)
fun k(a: Comparable<String>, b: Comparable<CharSequence>) = listOf(a, b)
fun l(a: LE<Int?>, b: LE<String?>) = listOf(a, b)
fun <T> m(a: LE<T>, b: LE<String?>) = listOf(a, b)
