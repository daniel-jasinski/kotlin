// K2: expression 'x' of type 'Int' cannot be invoked as a function. Function 'invoke()' is not found.
annotation class A(val x: Int = 1)
fun f(a: A) = a.x()
