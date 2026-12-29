// K2: type in a class literal cannot be nullable.
typealias N<T> = List<T>?
val a = N::class
