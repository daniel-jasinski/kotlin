package forms.o10
fun interface A<T> { fun a(x: T): Int }
fun <T> h(a: A<T>) = 1
fun h(b: (String) -> Int) = ""
fun f() = h { 1 }
fun g() = h { x: Int -> 1 }
