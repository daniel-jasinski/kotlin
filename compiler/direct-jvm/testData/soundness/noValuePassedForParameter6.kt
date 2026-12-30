// K2: no value passed for parameter 'p1'.
fun f(b: Long.() -> Long) = with(1) { b() }
