// K2: argument type mismatch.
// FILE: J.java
import java.util.List;
public class J { public static int sum(List<Integer> all) { return 0; } }
// FILE: a.kt
fun f() = J.sum(listOf("a"))
