// K2: cannot infer type for type parameter 'P'. Specify it explicitly.
class B<T>
fun <P> build(f: B<P>.() -> Unit): B<P> = TODO()
fun t() { build { class build { val z: B<String> get() = this@build } } }
