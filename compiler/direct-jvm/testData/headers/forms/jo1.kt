package forms.jo1
interface LE<in I, out O>
fun h(a: LE<String, Int>, b: LE<CharSequence, Int>) = listOf(a, b)
