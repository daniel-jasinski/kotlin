package forms.la2
fun f(b: Boolean) = if (b) { { x: Int -> x + 1 } } else { { x -> x + 2 } }
