// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun f(p: P<String>) {}
fun n(): String? = null
fun t() = f(::n)
// FILE: box.kt
fun box() = "OK"
