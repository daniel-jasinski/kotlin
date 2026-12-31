package forms.nk16
fun f(g: ((String) -> Int)?, b: Boolean) = g ?: if (b) { { it.length } } else { { 2 } }
