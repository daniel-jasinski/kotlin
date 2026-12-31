// K2: return type mismatch: expected 'Int', actual 'Int?'.
fun f(m: java.util.concurrent.ConcurrentMap<String, Int>, n: Int?) = m.getOrPut("") { n }
