package forms.nk4
fun f(g: ((String) -> Int)?): Int { val h = g ?: { it.length }; return h("abc") }
