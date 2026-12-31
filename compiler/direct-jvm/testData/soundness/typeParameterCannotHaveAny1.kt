// K2: type parameter cannot have any other bounds if it's bounded by another type parameter.
fun <T, A, B> f(a: A, b: B) where A : T, A : Comparable<Int>, B : T, B : Comparable<Int> = listOf(a, b)
