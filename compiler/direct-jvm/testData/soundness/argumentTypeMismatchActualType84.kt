// K2: argument type mismatch: actual type is 'Int', but 'String' was expected.
fun <T> List<T>.bar(x: T) {}
fun f() { List<String>::bar.invoke(listOf(), 1) }
