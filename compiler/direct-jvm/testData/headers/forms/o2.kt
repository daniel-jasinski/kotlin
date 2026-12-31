package forms.o2
fun interface A { fun a(x: Int): Int }
fun interface B : A
fun h(a: A) = 1
fun h(b: B) = ""
fun f() = h { it }
