// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) = p.get()
fun n(): String? = null
fun s() = "OK"
fun box() = "OK" + f<String?>(::n).let { "" }
