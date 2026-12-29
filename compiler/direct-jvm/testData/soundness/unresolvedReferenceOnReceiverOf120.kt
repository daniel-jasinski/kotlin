// K2: unresolved reference 'length' on receiver of type 'Any?'.
// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> l() { return null; } public Map<String, T> m() { return null; } public T t() { return null; } public void p(List<String> x) {} public Comparable<String> c() { return null; } public List<String> f; }
// FILE: b.kt
fun t() = G.r.l()[0].length
