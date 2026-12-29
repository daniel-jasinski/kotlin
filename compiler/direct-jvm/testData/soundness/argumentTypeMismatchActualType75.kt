// K2: argument type mismatch: actual type is 'Nothing?', but 'Any' was expected.
fun s(x: Any) {}
fun t() { s(java.util.Collections.singletonList(null)[0]) }
