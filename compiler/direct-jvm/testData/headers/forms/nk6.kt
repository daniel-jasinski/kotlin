package forms.nk6
fun f(g: ((String) -> Int)?): Int { val h = g ?: { s: Any -> 1 }; return h("abc") }
