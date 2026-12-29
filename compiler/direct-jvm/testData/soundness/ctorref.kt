// K2: annotation class cannot be instantiated.
annotation class A(val x: Int = 1)
fun f() = ::A
