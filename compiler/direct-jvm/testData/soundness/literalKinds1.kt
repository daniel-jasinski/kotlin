// K2: type mismatch: inferred type is 'UInt', but 'Int' was expected.
fun <E> pick(a: E, b: E): E = a
fun box(): String { val c = true; val k = pick(6u, 5); return "" + k + (k as Any).javaClass }
