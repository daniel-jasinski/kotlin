// K2: assignment type mismatch: actual type is 'List<String>', but '<anonymous><String>' was expected.
private fun <T> b(x: T) = object : Iterable<T> { override fun iterator() = listOf(x).iterator() }
fun f() { var z = b(""); z = listOf("") }
