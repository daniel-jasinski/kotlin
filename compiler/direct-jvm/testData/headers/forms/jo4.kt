package forms.jo4
interface LE<in I>
fun h(a: LE<List<String>>, b: LE<Collection<Any>>) = listOf(a, b)
