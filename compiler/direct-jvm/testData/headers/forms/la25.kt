package forms.la25
fun f(b: Boolean) { val c = if (b) { { x: Int -> println(x) } } else { { _ -> println() } }; c(1) }
