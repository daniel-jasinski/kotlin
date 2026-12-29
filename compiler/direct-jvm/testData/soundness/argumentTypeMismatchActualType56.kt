// K2: argument type mismatch: actual type is 'Nothing?', but 'Int!' was expected.
typealias J<T> = java.util.concurrent.atomic.AtomicReference<T>
fun f() { val j = J<Int>(null) }
