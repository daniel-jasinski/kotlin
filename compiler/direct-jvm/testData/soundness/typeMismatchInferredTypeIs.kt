// K2: type mismatch: inferred type is 'String?', but 'String' was expected.
fun <T> find(id: Int): T? = null
fun f(a: Any) { val x = find(1) as String; println(x) }
