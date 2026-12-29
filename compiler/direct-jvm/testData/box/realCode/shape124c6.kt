// FILE: P.java
public interface P<T> { T get(); static <T> void f(P<T> p) {} }
// FILE: b.kt
fun n(): String? = null
fun t() { P.f<String>(::n); P.f<String> { n() } }
// FILE: box.kt
fun box() = "OK"
