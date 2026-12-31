// K2: type mismatch: inferred type is 'Int', but 'UInt' was expected. fun box(): String { val c = true; val k = try { 5 } catch (e: Exception) { 6u }; return "" + k +
fun <E> pick(a: E, b: E): E = a
fun box(): String { val c = true; val k = try { 5 } catch (e: Exception) { 6u }; return "" + k + (k as Any).javaClass }
