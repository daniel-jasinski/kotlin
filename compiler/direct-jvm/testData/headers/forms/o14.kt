package forms.o14
fun interface A { fun a(x: Int) : Int }
fun h(a: A) = 1
fun h(b: Int.() -> Int) = ""
fun f() = h { 1 }
fun g() = h { x -> x }
fun i() = h { this }
