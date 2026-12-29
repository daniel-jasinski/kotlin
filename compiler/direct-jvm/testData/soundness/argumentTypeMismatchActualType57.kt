// K2: argument type mismatch: actual type is 'Int?', but 'Int!' was expected.
typealias J<T> = java.util.concurrent.atomic.AtomicReference<T>
fun f(x: Int?) { val j = J<Int>(x) }
