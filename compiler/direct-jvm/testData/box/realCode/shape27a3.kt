// FILE: a.kt
fun f(b: JB<*>, r: JR) { b.on(r, b) }
fun g(x: X, c: C1, o: O2) { x.bindR(c.trace, o) }
class O2; class C1(val trace: String)
// FILE: JB.java
public class JB<T> { public void on(JR r, JB<?> t) {} }
// FILE: JR.java
public class JR {}
// FILE: X.java
import org.jetbrains.annotations.*;
public interface X { <D> void bindR(@NotNull String t, @NotNull D d); }
// FILE: box.kt
fun box() = "OK"
