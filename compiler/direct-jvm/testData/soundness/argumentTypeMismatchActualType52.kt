// K2: argument type mismatch: actual type is 'Char', but 'String' was expected.
fun f(m: Map<String, String>) = m.getOrElse('c') { "" }
