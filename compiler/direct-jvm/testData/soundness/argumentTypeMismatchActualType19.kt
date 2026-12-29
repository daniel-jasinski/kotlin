// K2: argument type mismatch: actual type is 'V (of fun <K, V> f)', but 'V (of fun <K, V> f) & Any' was expected.
fun <K, V> f(m: HashMap<K, V>, k: K, v: V) { m.merge(k, v) { a, b -> b } }
