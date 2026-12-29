// K2: 'Array<Nothing>' is an invalid array type.
typealias A<T> = Array<T>
fun f(x: List<A<Nothing>>) {}
