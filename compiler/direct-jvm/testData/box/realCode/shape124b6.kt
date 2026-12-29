// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> getL() { return new ArrayList<>(); } }
// FILE: b.kt
fun box() = if (G.r.l.size == 0) "OK" else "no"
