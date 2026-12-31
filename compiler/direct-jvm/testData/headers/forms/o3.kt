package forms.o3
fun h(a: Runnable) = 1
fun h(b: () -> Unit) = ""
fun f() = h { }
fun g(x: () -> Unit) = h(x)
fun i(x: Runnable) = h(x)
