package forms.so11
fun f(b: Boolean) = if (b) 1 else "a"
fun g(b: Boolean) = if (b) 1.0 else 2u
fun h(b: Boolean) = listOf(listOf(1), listOf("a"))
fun i() = listOf(1, "a", 'c', 2L)
fun j() = mutableListOf(mutableListOf(1), mutableListOf("a"))
