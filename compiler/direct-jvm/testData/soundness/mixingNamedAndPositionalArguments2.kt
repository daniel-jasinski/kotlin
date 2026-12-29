// K2: mixing named and positional arguments is not allowed unless the order of the arguments matches the order of the parameters.
fun f(a: Int = 1, vararg b: Int, c: String = "") = b.size
fun t() = f(1, 2, c = "", 3)
