// K2: argument type mismatch: actual type is '() -> String', but '() -> String' was expected.
fun u(x: Any?) {}
fun t() { val r: () -> String = fun(): String { u(TODO()) } }
