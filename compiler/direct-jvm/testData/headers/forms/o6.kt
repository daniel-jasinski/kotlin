package forms.o6
fun interface A { fun a() }
fun h(a: A) = 1
fun h(b: Any) = ""
fun f() = h { }
fun g(x: () -> Unit) = h(x)
fun i(x: A) = h(x)
