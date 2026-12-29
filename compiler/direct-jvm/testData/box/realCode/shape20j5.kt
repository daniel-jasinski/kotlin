// FILE: a.kt
interface Ann { val a: String?; val b: String; val c: String? }
fun f(x: AI) { x.b.length; val q: String? = x.a; val r: String = x.b; val n: String? = x.b }
fun g(x: AI) = x.b
fun box() = "OK"
// FILE: AI.java
public abstract class AI implements Ann { public String getA() { return null; } public String getB() { return null; } }
