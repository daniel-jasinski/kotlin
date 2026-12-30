// K2: argument type mismatch: actual type is 'Unit', but 'Long' was expected.
class B<T> { fun yi(t: T) {}; fun get(): T = TODO() }
fun <T> build(f: B<T>.() -> Unit): B<T> = B<T>().also { it.f() }
fun g(y: Long) {}
fun t() { build { yi(1L); g(yi(2L)) } }
