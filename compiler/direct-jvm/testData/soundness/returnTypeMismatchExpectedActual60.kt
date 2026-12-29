// K2: return type mismatch: expected 'String!', actual 'String?'.
// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) {}
fun n(): String? = null
fun t() = f<String> { n() }
