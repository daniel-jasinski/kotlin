package forms.nk7
fun f(g: ((String) -> Any)?): Any { val h = g ?: { it.length }; return h("abc") }
