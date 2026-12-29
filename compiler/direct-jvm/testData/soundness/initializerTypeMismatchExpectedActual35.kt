// K2: initializer type mismatch: expected 'Int', actual 'List<String>'.
fun <T : Number> nl(): List<T> = listOf()
fun f(a: ArrayList<String>?) { val x = a ?: nl(); val y: Int = x }
