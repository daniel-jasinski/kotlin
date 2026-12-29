// K2: return type mismatch: expected 'String!', actual 'Nothing?'.
// FILE: P.java
public interface P<T> { T get(); static String j() { return null; } }
// FILE: b.kt
fun <T> f(p: P<T>) = p.get()
fun <T> g(p: P<out T>, q: P<T>) = p.get()
class M<T>(val p: P<T>) { fun a(q: P<T>) = q.get() }
fun n(): String? = null
fun s() = "OK"
fun t(b: Boolean) = f<String> { if (b) return@f null; "" }
