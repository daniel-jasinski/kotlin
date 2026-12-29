// K2: initializer type mismatch: expected 'String', actual 'String?'.
interface Ann { val a: String?; val b: String; val c: String? }
fun f(x: AI) { val q: String = x.a }
// FILE: AI.java
public abstract class AI implements Ann { public String getA() { return null; } public String getB() { return null; } }
