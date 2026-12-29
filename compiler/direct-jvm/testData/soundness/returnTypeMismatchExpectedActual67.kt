// K2: return type mismatch: expected 'String!', actual 'String?'.
// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) = p.get()
fun n(): String? = null
fun s() = "OK"
fun box(): String { f<String> { return@f n() }; return "OK" }
