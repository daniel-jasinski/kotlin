// FILE: a.kt
object O { val S = java.util.Collections.unmodifiableSet(java.util.HashSet<Int>(listOf(1))); }
fun f(i: Int) = O.S.contains(i)
fun g(p: J) = p.items().contains(p.one()) || p.one() in p.items() || p.list().contains("x")
fun h(m: Map<J, String>, j: J.K) = m[j]
fun box() = if (f(1)) "OK" else "no"
// FILE: J.java
import java.util.*;
public interface J { Set<Integer> items(); int one(); List<Object> list(); interface K extends J {} }
