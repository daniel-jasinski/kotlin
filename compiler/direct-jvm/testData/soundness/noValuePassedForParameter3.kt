// K2: no value passed for parameter 'b'.
fun rf(d: Any, b: Int, c: Int = 1) = b
val x = rf(1, c = 1, 3)
