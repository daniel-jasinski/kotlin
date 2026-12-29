// FILE: P.java
public interface P<T> { T get(); }
// FILE: b.kt
fun n(): String? = null
fun t() { P<String>(::n) }
// FILE: box.kt
fun box() = "OK"
