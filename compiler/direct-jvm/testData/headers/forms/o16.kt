package forms.o16
fun interface A { fun a(): Any }
fun interface B { fun a(): String }
fun h(a: A) = 1
fun h(b: B) = ""
fun f() = h { "" }
fun g(x: () -> String) = h(x)
fun i(x: () -> Any) = h(x)
