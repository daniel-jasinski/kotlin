// K2: return type mismatch: expected 'String', actual 'String?'.
// FILE: J.java
public class J { public static String n() { return null; } public static String s() { return "OK"; } }
// FILE: a.kt
fun f(p: String?): String { var b: String? = J.n(); return b }
