// K2: no context argument for 'a: Int' found.
context(a: Int) fun f() = a
fun g() = f(a = 1)
