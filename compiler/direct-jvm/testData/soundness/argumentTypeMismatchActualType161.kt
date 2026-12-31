// K2: argument type mismatch: actual type is 'Int?', but 'Int' was expected.
fun f(s: java.util.TreeMap<String, Int>, c: Int?) { s.putIfAbsent("", c) }
