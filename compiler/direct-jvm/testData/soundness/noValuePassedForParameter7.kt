// K2: no value passed for parameter 'x'.
fun <T> t(x: T): T = x
fun f() { var c: Int = 1
c = t() }
