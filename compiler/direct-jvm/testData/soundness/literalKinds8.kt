// K2: type mismatch: inferred type is 'Int', but 'UInt' was expected.
fun <E> pick(a: E, b: E): E = a
fun box(): String { val c = true; val k = when { c -> 5; else -> 6u }; return "" + k + (k as Any).javaClass }
