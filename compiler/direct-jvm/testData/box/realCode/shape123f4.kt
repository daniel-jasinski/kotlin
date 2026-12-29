// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) {}
fun n(): String? = null
fun s() = ""
fun t() { f(::n); f<String?>(::n); f<String>(::s); P<String> { n() } }
fun box() = "OK"
