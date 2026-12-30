// K2: argument type mismatch: actual type is '() -> String', but 'Any' was expected.
fun u(x: Any?) {}
fun t() { val r = fun(): String { u(TODO()) } }
