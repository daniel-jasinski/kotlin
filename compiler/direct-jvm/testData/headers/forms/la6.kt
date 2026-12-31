package forms.la6
fun f(b: Boolean) = if (b) { { x: Int -> x + 1 } } else { { x: String -> x.length } }
