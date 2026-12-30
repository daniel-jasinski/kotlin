// K2: argument type mismatch: actual type is 'Unit', but 'String' was expected.
fun u(x: Any?) {}
fun s(x: String) {}
fun t(q: Boolean) { s(u(TODO())) }
