// K2: accidental override: The following declarations have the same JVM signature (remove(Ljava/lang/Object;)Ljava/lang/Object;)
abstract class M<K, V> : Map<K, V> { public fun remove(key: Any?): V? = null }
