package layers.use

fun twice(name: String) = double(name)
fun cents(name: String): Long = twice(name)?.cents?.count ?: 0
val shown = double("a").toString()
fun both() = listOf(double("a"), double("b")).filterNotNull().map { it + it }
