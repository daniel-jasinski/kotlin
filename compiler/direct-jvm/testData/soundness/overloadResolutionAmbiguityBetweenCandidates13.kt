// K2: overload resolution ambiguity between candidates:
context(a: Int) val x get() = ""
val x get() = 2
context(a: Int) fun f() { val s: String = x }
