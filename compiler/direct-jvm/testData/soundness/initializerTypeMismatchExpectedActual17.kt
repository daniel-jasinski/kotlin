// K2: initializer type mismatch: expected 'List<String>', actual 'List<String?>'.
fun f(l: List<String>) { val a: List<String> = l.flatMap { listOf(it, null) } }
