// K2: type inference failed. The value of the type parameter 'T' must be mentioned in input types (argument types,
fun f() = listOf(1, "a").indexOf(2.0)
fun g() = listOf(1, "a").indexOf('c')
fun h() = listOf("b", 'c').indexOf(1)
fun i() = listOf("b", 'c').indexOf(true)
