// K2: type alias expands to 'T (of typealias A<T>)', which is not a class, interface, or object.
typealias A<T> = T
fun f(a: A<*>) = 1
