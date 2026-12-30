// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class C<out T>
fun <T> mk(f: C<T>.() -> Unit): T = TODO()
fun s(x: C<String>) {}
fun t() { mk { val self = this; self as C<String>; s(self) } }
