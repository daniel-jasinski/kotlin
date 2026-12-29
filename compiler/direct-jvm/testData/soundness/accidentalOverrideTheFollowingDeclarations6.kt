// K2: accidental override: The following declarations have the same JVM signature (put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;)
abstract class M<K, V> : Map<K, V> { public fun put(key: K?, v: V): V? = null }
