package forms.la19
fun f(b: Boolean) = if (b) { { x: Int -> x + 1 } } else if (!b) { { x -> x * 2 } } else { { it } }
