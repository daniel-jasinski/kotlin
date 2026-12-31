package forms.o25
fun interface A { fun a(): String }
fun h(vararg a: A) = 1
fun h(b: () -> String) = ""
fun f() = h({ "" })
fun g() = h({ "" }, { "" })
fun i() = h { "" }
