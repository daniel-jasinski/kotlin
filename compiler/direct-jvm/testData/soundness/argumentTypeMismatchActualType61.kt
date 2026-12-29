// K2: argument type mismatch: actual type is 'I<String>', but 'I<Int>' was expected.
class I<T>
fun <T> eq(a: I<T>, b: I<T>) = 1
fun t() = eq(I<Int>(), I<String>())
