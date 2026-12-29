// K2: the argument passed for parameter 'name' must be a literal: it can be requested before constant expressions are evaluated.
@JvmName("a" + "b") fun f() {}
fun box() = "OK"
