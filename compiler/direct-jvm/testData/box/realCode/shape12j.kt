// FILE: a.kt
val U1 = J.k("a"); val U3: List<String> = U1 
// FILE: J.java
import java.util.*;
public class J { public static <T> List<T> k(T x) { return null; } }
// FILE: box.kt
fun box() = "OK"
