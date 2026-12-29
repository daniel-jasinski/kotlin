// K2: inapplicable candidate(s): fun n(): String?
// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) {}
fun n(): String? = null
fun t() = f<String>(::n)
