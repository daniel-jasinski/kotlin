// K2: argument type mismatch: actual type is '() -> String', but '() -> String' was expected.
fun t() { val r: () -> String = fun(): String { while (true) {} } }
