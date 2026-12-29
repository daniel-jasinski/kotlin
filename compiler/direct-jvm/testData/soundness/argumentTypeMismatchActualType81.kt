// K2: argument type mismatch: actual type is 'Int', but 'String?' was expected.
fun <T> T.bar(x: T) {}
fun f() { String?::bar.invoke(null, 1) }
