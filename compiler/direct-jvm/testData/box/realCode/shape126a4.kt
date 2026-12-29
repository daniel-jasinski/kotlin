// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) = p.get()
fun n(): String? = null
fun s() = "OK"
fun box(): String { val x = f<String> { "OK" }; return x }
