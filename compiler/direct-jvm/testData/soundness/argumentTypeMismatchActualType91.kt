// K2: argument type mismatch: actual type is 'Unit', but 'Long' was expected.
interface B<T> { fun yield(t: T); fun get(): T }
fun <T> build(f: B<T>.() -> Unit): T = TODO()
fun <X> sel(x: X, y: Long): X = x
fun t() { build { yield(1L); sel(get(), yield(2L)) } }
