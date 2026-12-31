package forms.o11
fun interface A<T> { fun a(x: T): Int }
fun <T> h(a: A<T>, x: T) = 1
fun <T> h(b: (T) -> Int, x: T) = ""
fun f() = h({ 1 }, "")
