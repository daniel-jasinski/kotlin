// K2: overload resolution ambiguity between candidates:
fun interface A { fun a(x: Int): Int }
fun interface B { fun b(x: Int): Int }
fun h(a: A) = 1
fun h(b: B) = ""
fun f() = h { it }
