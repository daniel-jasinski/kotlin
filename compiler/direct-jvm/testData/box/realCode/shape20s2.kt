// FILE: a.kt
abstract class RC<D : CharSequence>; class CC<R : CC<R>>
class C : J() { override fun <D : CharSequence> rec(a: RC<D>, b: CC<*>, c: RC<out CharSequence>) {} }
fun box() = "OK"
// FILE: J.java
import org.jetbrains.annotations.*;
public class J { public <D extends CharSequence> void rec(@NotNull RC<D> a, @NotNull CC<?> b, @NotNull RC<?> c) { } }
