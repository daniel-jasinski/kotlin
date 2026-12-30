// K2: return type mismatch: expected 'B<String>', actual 'build'.
class B<T>
fun <P> build(f: B<P>.() -> Unit): B<P> = TODO()
fun t() { build<String> { class build { val z: B<String> get() = this@build } } }
