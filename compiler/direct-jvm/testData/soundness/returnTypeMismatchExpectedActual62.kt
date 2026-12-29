// K2: return type mismatch: expected 'List<String>', actual '(MutableList<Any?>..List<*>?)'.
// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> l() { return null; } public String s() { return ""; } public T t() { return null; } public List<T> lt() { return null; } }
// FILE: b.kt
fun t(): List<String> = G.r.l()
