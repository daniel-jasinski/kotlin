// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
// FILE: B.java
import org.jetbrains.annotations.*;
public class B<T> { public B(T b) { } public static <T extends @NotNull Object> void f(B<T> t) { } }
// FILE: b.kt
fun t(x: String?) { val b = B(null); B.f(b); B.f<String>(B(null)) }
