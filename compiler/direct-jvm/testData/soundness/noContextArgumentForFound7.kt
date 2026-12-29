// K2: no context argument for 'a: Int' found.
context(a: Int) val x: Int get() = 1
fun f() = ::x
