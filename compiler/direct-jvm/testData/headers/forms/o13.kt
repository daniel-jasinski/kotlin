package forms.o13
fun h(a: Runnable, x: Int = 1) = 1
fun h(b: () -> Unit, x: String = "") = ""
fun f() = h({ })
