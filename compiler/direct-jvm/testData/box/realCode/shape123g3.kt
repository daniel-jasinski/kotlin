// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> l() { return null; } public String s() { return ""; } public T t() { return null; } public List<T> lt() { return null; } }
// FILE: b.kt
fun t(): String = G.r.s()
fun box() = "OK"
