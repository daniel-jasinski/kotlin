// K2: argument type mismatch: actual type is 'Class<CapturedType(in String!)>!', but 'Class<String>' was expected.
fun b(c: Class<String>) = 1
fun f(c: Class<String>) = b(c.superclass)
