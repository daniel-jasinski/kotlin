// K2: for-loop range must have an 'iterator()' method.
operator infix fun Int.invoke(i: Int) = this * i
fun f() { for (i in 1 invoke 2) {} }
