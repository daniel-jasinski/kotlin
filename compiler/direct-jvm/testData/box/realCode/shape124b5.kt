// FILE: G.java
import java.util.*;
public class G<T> { public static G r = new G(); public List<String> getL() { return new ArrayList<>(); } }
// FILE: b.kt
fun t(): List<String> = G.r.l
// FILE: box.kt
fun box() = "OK"
