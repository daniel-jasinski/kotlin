package forms.o9
fun interface A { fun a(): Int }
fun h(a: A?) = 1
fun h(b: () -> Int) = ""
fun f() = h { 1 }
