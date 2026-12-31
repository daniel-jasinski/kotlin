package forms.nl11
fun f(g: ((String) -> Int)?, h: ((String) -> Int)?): Int { val k = g ?: h ?: { it.length }; return k("") }
