// K2: suspend function 'suspend fun foo(x: Int): String' can only be called from a coroutine or another suspend function.
// FILE: I.kt
interface I { suspend fun foo(x: Int): String }
// FILE: J.java
import kotlin.coroutines.Continuation;
public abstract class J implements I { public Object foo(int x, Continuation<? super String> c) { return null; } }
// FILE: b.kt
fun t(j: J, c: kotlin.coroutines.Continuation<String>) = j.foo(1, c)
