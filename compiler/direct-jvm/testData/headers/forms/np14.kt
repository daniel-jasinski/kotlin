package forms.np14
fun <K, V> i(m: Map<K, V>, c: K, v: V) = m.getOrDefault(c, v)
fun <K, V> i2(m: Map<K, V>, c: K, v: V) = m.getOrDefault(c, null)
