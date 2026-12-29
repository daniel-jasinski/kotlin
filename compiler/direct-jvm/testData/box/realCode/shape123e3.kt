// FILE: I.kt
interface I { suspend fun foo(x: Int): String }
// FILE: J.java
public abstract class J implements I { public Object foo(int x) { return null; } }
// FILE: b.kt
fun t(j: J) = j.foo(1)
// FILE: box.kt
fun box() = "OK"
