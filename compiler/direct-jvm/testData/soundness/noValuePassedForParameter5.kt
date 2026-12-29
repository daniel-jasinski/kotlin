// K2: no value passed for parameter 'b'.
fun f(a: Int, b: Int, c: Int) = a
fun t() = f(1, c = 2, 3)
