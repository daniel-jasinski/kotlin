package sample.calc
fun triple(value: Int): Int = value * 3
fun plus(x: Int, y: Int): Int = x + y
fun <T> identity(value: T): T = value
fun invertChoice(test: Boolean, left: String, right: String): String = if (test) right else left
fun match(text: String): Boolean = text.trimEnd().endsWith('!', true)
