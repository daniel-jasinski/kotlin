package forms.la20
fun f(b: Boolean) { val c = if (b) { { x: Int -> println(x) } } else { { x -> x } }; c(1) }
