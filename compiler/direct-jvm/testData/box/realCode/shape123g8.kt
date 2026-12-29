// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> f; public Map<String, List<T>> m; public static List raw; }
// FILE: b.kt
fun t(): List<Any?> = G.raw
fun u(): Int = G.raw.size
fun box() = "OK"
