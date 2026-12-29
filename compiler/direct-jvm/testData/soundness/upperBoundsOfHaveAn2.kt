// K2: upper bounds of 'E' have an empty intersection.
class Foo; interface I
fun <E> bar(e: E) where E : Foo, E : I {}
