package forms.lamB
fun f(b: Boolean) = if (b) { { x: Int -> x + 1 } } else { { x -> x + 2 } }
