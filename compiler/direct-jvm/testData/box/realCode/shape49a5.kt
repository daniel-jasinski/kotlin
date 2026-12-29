// FILE: J.java
public class J { public static String n() { return null; } public static java.util.List<String> s() { return new java.util.ArrayList<>(); } }
// FILE: a.kt
fun g(p: Any?, z: Boolean): Int { var b = p; b = J.s(); b.add("a"); return b.size }
fun h(p: List<String>?, z: Boolean): Int { var b = p; b = J.s(); b.add("a"); return b.size }
fun box() = if (g(1, true) == 1 && h(null, true) == 1) "OK" else "no"
