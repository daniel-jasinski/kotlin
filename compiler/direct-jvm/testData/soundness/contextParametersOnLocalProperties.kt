// K2: context parameters on local properties are unsupported.
fun f() { context(a: Int) val x: Int get() = 1 }
