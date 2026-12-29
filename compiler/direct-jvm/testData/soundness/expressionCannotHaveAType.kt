// K2: expression cannot have a type of 'Array<Nothing>'.
typealias A<T> = Array<T>
fun f() { val x = listOf<A<Nothing>>() }
