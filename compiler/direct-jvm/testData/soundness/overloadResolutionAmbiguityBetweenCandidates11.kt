// K2: overload resolution ambiguity between candidates:
class C { val x get() = 2; context(a: Int) val x get() = "" }
context(a: Int) fun f(c: C) { val s: String = c.x }
