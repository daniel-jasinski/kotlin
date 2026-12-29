// K2: method 'iterator()' is ambiguous for this expression. Applicable candidates:
class B<T> { var s: T? = null; fun set(v: T) { s = v }; fun get(): T = s as T; var p: T
  get() = s as T
  set(v) { s = v } }
fun <P> build(f: B<P>.() -> Unit): B<P> = B<P>().apply(f)
fun <P> buildIt(f: (B<P>) -> Unit): B<P> = B<P>().also(f)
fun <T> id(t: T): T = t
fun str(s: String) {}
fun <T> same(a: T, b: T) {}
fun f() { build { for (x in get()) {}; set(listOf(1)) } }
