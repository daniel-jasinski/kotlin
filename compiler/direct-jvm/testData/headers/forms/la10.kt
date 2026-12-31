package forms.la10
fun f(b: Boolean) = if (b) { { x: Int, y: String -> x } } else { { x, y -> y.length + x } }
