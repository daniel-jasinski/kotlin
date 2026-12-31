package forms.jo2
interface LE<in I, out O>
fun h(a: LE<String, Int>, b: LE<Int, Int>) = listOf(a, b)
