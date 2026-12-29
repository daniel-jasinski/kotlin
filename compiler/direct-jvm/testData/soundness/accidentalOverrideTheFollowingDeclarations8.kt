// K2: accidental override: The following declarations have the same JVM signature (add(Ljava/lang/Object;)Z)
abstract class M<E> : Collection<E> { public fun add(e: E?): Boolean = true }
