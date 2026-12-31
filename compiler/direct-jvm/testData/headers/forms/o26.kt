package forms.o26
fun interface A { fun a(x: Int): String }
class C : (Int) -> String, A { override fun invoke(x: Int) = ""; override fun a(x: Int) = "" }
class D : (Int) -> String { override fun invoke(x: Int) = "" }
fun h(a: A) = 1
fun h(b: (Int) -> String) = ""
fun g(d: D) = h(d)
