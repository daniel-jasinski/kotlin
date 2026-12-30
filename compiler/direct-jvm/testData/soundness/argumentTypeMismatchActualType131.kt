// K2: argument type mismatch: actual type is '() -> String', but '() -> String' was expected.
fun t(q: Boolean) { val r: () -> String = fun(): String { if (q) { while (true) {} } else { throw Exception() } } }
