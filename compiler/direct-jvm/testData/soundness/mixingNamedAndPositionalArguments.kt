// K2: mixing named and positional arguments is not allowed unless the order of the arguments matches the order of the parameters.
fun rf(vararg d: Int, c: Int = 1) = c
val x = rf(1, 2, c = 3, 4)
