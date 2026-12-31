// K2: argument type mismatch: actual type is 'Int?', but 'Int' was expected.
fun f(s: java.util.concurrent.ConcurrentSkipListMap<String, Int>, c: Int?) { s.put("", c) }
