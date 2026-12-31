package forms.o20
fun interface A { fun a(): Int }
fun h(a: A) = 1
fun h(b: () -> Int) = ""
fun one() = 1
fun f() = h(::one)
