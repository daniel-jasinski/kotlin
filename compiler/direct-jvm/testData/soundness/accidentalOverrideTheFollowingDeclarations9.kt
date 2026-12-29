// K2: accidental override: The following declarations have the same JVM signature (remove(Ljava/lang/Object;)Z)
abstract class M<E> : Collection<E> { public fun remove(e: E?): Boolean = true }
