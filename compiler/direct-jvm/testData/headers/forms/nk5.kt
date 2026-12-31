package forms.nk5
fun f(g: ((String) -> Int)?): Int { val h = g ?: { s: String -> s.length }; return h("abc") }
