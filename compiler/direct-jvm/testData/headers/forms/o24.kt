package forms.o24
fun interface A { fun a(): String }
fun h(a: A) = 1
fun h(b: (Int) -> String) = ""
fun one(x: Int = 1) = "1"
fun f() = h(::one)
