// K2: functional interface cannot have an abstract method with type parameters.
fun interface A { fun <T> x(t: T) }
