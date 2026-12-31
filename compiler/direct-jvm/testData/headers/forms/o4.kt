package forms.o4
fun h(a: Runnable) = 1
fun h(b: Any) = ""
fun f() = h { }
fun g(x: () -> Unit) = h(x)
fun i(x: Runnable) = h(x)
