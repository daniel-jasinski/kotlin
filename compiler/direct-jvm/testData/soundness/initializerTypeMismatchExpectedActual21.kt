// K2: initializer type mismatch: expected 'Int', actual 'Int?'.
fun f(m: java.util.TreeMap<String, Int>) { val r: Int = m.merge("a", 1) { a, b -> a + b } }
