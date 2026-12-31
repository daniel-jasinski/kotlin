package forms.la3
fun f(b: Boolean) = if (b) { { x -> x + 1 } } else { { x: Int -> x + 2 } }
