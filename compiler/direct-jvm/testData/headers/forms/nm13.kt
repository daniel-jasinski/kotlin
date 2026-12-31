package forms.nm13
class A<K, V> { fun g(m: MutableMap<K, MutableList<V>>, k: K, v: V) { m.getOrPut(k, ::ArrayList).add(v) } }
