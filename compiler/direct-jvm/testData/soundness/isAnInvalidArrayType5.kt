// K2: 'Array<Nothing>' is an invalid array type.
typealias A<T> = Array<T>
val x: List<A<Nothing>?> = listOf()
