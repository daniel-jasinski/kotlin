package forms.la13
fun f(b: Boolean) = if (b) { { x: Int -> x } } else null
fun g(b: Boolean) = if (b) null else { { x: Int -> x } }
