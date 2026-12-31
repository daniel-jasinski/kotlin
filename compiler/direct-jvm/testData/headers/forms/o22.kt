package forms.o22
fun h(a: Runnable) = 1
fun h(b: () -> Any) = ""
fun one() = "1"
fun f() = h(::one)
