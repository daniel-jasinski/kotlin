// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun <T> f(p: P<T>) {}
class M<T> { fun a(p: P<T>) {} }
fun n(): String? = null
fun t() { M<String>().a(::n) }
// FILE: box.kt
fun box() = "OK"
