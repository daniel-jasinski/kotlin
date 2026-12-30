// K2: return type mismatch: expected 'B<String>', actual 'build'.
class B<T>
fun build(f: B<String>.() -> Unit) {}
fun t() { build { class build { val z: B<String> get() = this@build } } }
