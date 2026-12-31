// K2: type mismatch: inferred type is 'Int', but 'UInt' was expected.
fun <E> pick(a: E, b: E): E = a
fun box(): String { val c = true; val k = mapOf(1 to 5, 2 to 6u); return "" + k + (k as Any).javaClass }
