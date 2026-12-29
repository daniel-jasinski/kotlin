// K2: overload resolution ambiguity between candidates:
context(a: Int) fun f() = 1
fun f() = 2
context(a: Int) fun g() = f()
fun h() = f()
