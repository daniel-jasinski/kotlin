package forms.jo6
interface LE<in I>; interface P<out F> : LE<CharSequence>
fun h(a: LE<String>, b: P<*>) = listOf(a, b)
