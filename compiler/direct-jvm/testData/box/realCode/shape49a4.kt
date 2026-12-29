// FILE: J.java
public class J { public static String n() { return null; } public static String s() { return "OK"; } }
// FILE: a.kt
fun f(p: Any?, z: Boolean): String { var b = p; b = J.n(); return b }
fun g(p: Any?, z: Boolean): Int { var b = p; b = J.s(); return b.length }
fun box() = if (g(1, true) == 2) "OK" else "no"
