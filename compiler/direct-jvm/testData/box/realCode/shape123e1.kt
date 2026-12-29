// FILE: I.kt
interface I { suspend fun foo(x: Int): String }
// FILE: J.java
import kotlin.coroutines.Continuation;
public abstract class J implements I { public Object foo(int x, Continuation<? super String> c) { return null; } }
// FILE: b.kt
suspend fun t(j: J) = j.foo(1)
// FILE: box.kt
fun box() = "OK"
