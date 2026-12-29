// K2: initializer type mismatch: expected 'List<Int>', actual 'List<Int>?'.
fun f(x: String?) { val a: List<Int> = x?.let { emptyList() } }
