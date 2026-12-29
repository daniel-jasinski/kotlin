// K2: argument type mismatch: actual type is 'String?', but 'String' was expected.
fun f(s: Collection<String>, c: String?) { (s as ArrayList).add(c) }
