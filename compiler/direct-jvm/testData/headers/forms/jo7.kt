package forms.jo7
interface LE<in I>; interface P<out F> : LE<CharSequence>
fun h(a: List<LE<String>>, b: List<P<*>>): List<LE<String>> = a + b
