// K2: for-loop range must have an 'iterator()' method.
operator infix fun Int.invoke(i: Int) = this * i
fun f(b: Int) { for (i in b(1)) {} }
