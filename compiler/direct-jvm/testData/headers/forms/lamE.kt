package forms.lamE
fun f(b: Boolean) = if (b) { { x: Int -> x + 1 } } else { { it + 2 } }
