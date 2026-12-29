// K2: upper bounds of 'E' have an empty intersection.
fun <E> bar(e: E) where E : Unit, E : Comparable<E> {}
