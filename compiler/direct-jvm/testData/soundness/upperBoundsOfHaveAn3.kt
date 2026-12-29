// K2: upper bounds of 'E' have an empty intersection.
interface I
fun <E> bar(e: E) where E : Int, E : I {}
