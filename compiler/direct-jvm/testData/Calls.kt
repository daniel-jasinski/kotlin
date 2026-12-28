package sample.calc
fun compute(x: Int, y: Int): Int = triple(x) + plus(x, y)
fun relay(s: String): String = identity(s)
fun echo(x: Int): Int = x
fun echo(x: String): String = x
fun sent(s: String): String = echo(s)
