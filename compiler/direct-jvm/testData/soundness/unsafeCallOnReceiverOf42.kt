// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
interface Ann { val a: String?; val b: String; val c: String? }
fun f(x: AI) { x.a.length; x.b.length; x.c.length }
// FILE: AI.java
public abstract class AI implements Ann { public String getA() { return null; } public String getB() { return null; } }
