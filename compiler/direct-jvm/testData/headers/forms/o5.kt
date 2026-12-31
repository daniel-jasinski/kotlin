package forms.o5
fun h(a: Runnable) = 1
fun <T> h(b: T) = ""
fun f() = h { }
fun i(x: Runnable) = h(x)
fun j(x: () -> Unit) = h(x)
