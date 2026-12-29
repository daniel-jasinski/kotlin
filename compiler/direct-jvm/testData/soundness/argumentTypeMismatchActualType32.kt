// K2: argument type mismatch: actual type is 'String?', but 'String' was expected.
fun f(s: String?) { val m = java.util.HashMap<String, Int>(); m.put(s, 1) }
