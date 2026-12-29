// K2: anonymous functions cannot specify default values for their parameters.
suspend fun f() {}
val x = fun(a: Int = 1) = a
