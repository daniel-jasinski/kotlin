// K2: argument type mismatch: actual type is 'Long', but 'Unit' was expected.
class B<T> { fun yi(t: T) {}; fun get(): T = TODO() }
fun <T> build(f: B<T>.() -> Unit): B<T> = B<T>().also { it.f() }
fun g(y: Unit) {}
fun t() { build { g(get()); yi(1L) } }
