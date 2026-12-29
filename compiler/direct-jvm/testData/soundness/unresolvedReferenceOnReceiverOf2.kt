// K2: unresolved reference 'length' on receiver of type 'Comparable<*> & Serializable'.
class B<T> { var s: T? = null; fun set(v: T) { s = v }; fun get(): T = s as T; var p: T
  get() = s as T
  set(v) { s = v } }
fun <P> build(f: B<P>.() -> Unit): B<P> = B<P>().apply(f)
fun <P> buildIt(f: (B<P>) -> Unit): B<P> = B<P>().also(f)
fun <T> id(t: T): T = t
fun str(s: String) {}
fun <T> same(a: T, b: T) {}
fun f() { build { set("a"); set(1) }.get().length }
