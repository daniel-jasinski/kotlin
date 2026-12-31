package forms.o32
fun interface A { fun a(x: Int): String }
fun <T : A> h(a: T) = 1
fun h(b: (Int) -> String) = ""
fun g() = h { "" }
