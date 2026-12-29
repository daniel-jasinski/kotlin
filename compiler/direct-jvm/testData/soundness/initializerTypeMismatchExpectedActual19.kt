// K2: initializer type mismatch: expected 'Long', actual 'Int'.
fun f(l: List<String>) { val a: Long = l.sumOf { it.length } }
