package forms.la4
fun f(b: Boolean) = if (b) { { x: Int -> x + 1 } } else { { x -> x.toString() } }
