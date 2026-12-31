package forms.la24
fun f(b: Boolean) { val c = if (b) { { x: List<Int> -> println(x) } } else { { (x, y) -> println(x + y) } }; c(listOf(1, 2)) }
