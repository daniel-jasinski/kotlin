package forms.o15
fun interface A { fun Int.a() : Int }
fun h(a: A) = 1
fun h(b: (Int) -> Int) = ""
fun f() = h { 1 }
fun i() = h { it }
