// FILE: G.java
public interface G<T> { T invoke(); }
// FILE: b.kt
fun <T> f(): T = "OK" as T
fun <T> foo2(g: G<T>): T = g.invoke()
fun box(): String = foo2<String>(::f)
