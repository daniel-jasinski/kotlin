// K2: return type mismatch: expected 'T! (of fun <T : Any> h)', actual 'T? (of fun <T : Any> h)'.
// FILE: P.java
public interface P<T> { T get(); static String j() { return null; } }
// FILE: b.kt
fun <T> f(p: P<T>) = p.get()
fun <T> g(p: P<out T>, q: P<T>) = p.get()
class M<T>(val p: P<T>) { fun a(q: P<T>) = q.get() }
fun n(): String? = null
fun s() = "OK"
fun <T: Any> h(x: T?) = f<T> { x }
