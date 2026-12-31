package forms.jo17
fun h(a: MutableList<in Int>, b: MutableList<in String>, c: MutableList<in Number>) = listOf(listOf(a), listOf(b), listOf(c))
fun i(a: List<MutableList<in Int>>, b: List<MutableList<in String>>) = listOf(a, b)
fun j(a: List<MutableList<in Int>>, b: List<MutableList<in Number>>) = listOf(a, b)
fun k(a: List<MutableList<in Int>>, b: List<MutableList<Number>>) = listOf(a, b)
