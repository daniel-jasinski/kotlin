// K2: argument type mismatch: actual type is 'Int?', but 'Int' was expected.
fun f(s: java.util.concurrent.ConcurrentHashMap<String, Int>, c: Int?) { s.putIfAbsent("", c) }
