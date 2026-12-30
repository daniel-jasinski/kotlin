// K2: for-loop range must have an 'iterator()' method.
infix fun Int.g(i: Int) = i
fun f() { for (i in 1 g 2) {} }
