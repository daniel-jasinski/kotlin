// K2: accidental override: The following declarations have the same JVM signature (putAll(Ljava/util/Map;)V)
abstract class M<K, V> : Map<K, V> { public fun putAll(m: Map<K, V>) {} }
