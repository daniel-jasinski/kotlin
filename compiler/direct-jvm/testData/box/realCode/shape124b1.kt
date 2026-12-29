// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> l() { return new ArrayList<>(List.of("a")); } public Map<String, T> m() { return null; } public T t() { return null; } public void p(List<String> x) {} public Comparable<String> c() { return null; } public List<String> f = List.of("a"); }
// FILE: b.kt
fun box(): String { val l = G.r.l(); val s: Any? = l[0]; for (x in G.r.l()) println(x); G.r.f.size; val q: List<*> = G.r.l(); return if (l.size == 1 && s == "a") "OK" else "no" }
