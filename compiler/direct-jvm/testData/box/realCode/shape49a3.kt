// FILE: J.java
public class J { public static String n() { return null; } public static String s() { return "OK"; } }
// FILE: a.kt
fun f(p: String?, z: Boolean): String { var b = p; if (z) b = J.n() else b = "a"; return b }
// FILE: box.kt
fun box() = "OK"
