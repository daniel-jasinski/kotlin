// K2: type argument for reified type parameter 'T' was inferred to the intersection of ['Comparable<*>' & 'Serializ
fun d() = listOf(1, "", 2.0)
fun e() = listOf(1, 2L, 'c')
fun f() = listOf(null, 2L, 3)
fun g(b: Boolean) = if (b) 1 else 2.0
fun h() = mapOf("a" to 1, "b" to "", "c" to 2.0)
fun i() = arrayOf(1, "")
fun j() = listOf(listOf(1), listOf(""))
fun k() = listOf(1u, 2)
