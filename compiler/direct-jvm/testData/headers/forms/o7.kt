package forms.o7
fun interface A { fun a() }
fun h(a: A) = 1
fun <T> h(b: T) = ""
fun f() = h { }
fun g(x: () -> Unit) = h(x)
fun i(x: A) = h(x)
