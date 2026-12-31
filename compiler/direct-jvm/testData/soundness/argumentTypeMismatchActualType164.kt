// K2: argument type mismatch: actual type is 'String?', but '(String) -> Boolean' was expected.
fun f(s: java.util.TreeSet<String>, c: String?) { s.first(c) }
