package forms.o8
fun interface A { fun a(): Int }
fun h(a: A) = 1
fun h(b: () -> Unit) = ""
fun f() = h { 1 }
fun g() = h { "" }
