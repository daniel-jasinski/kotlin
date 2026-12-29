// K2: accidental override: The following declarations have the same JVM signature (addAll(Ljava/util/Collection;)Z)
abstract class M<E> : Collection<E> { public fun addAll(e: Collection<E?>): Boolean = true }
