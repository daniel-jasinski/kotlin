package forms.o23
fun h(a: Runnable) = 1
fun h(b: () -> Unit) = ""
fun one() = "1"
fun f() = h(::one)
