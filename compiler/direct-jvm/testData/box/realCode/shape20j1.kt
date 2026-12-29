// FILE: a.kt
interface Ann { val anns: String; val isV: Boolean; val opt: String? }
class K : AI() { override val opt: String? get() = null }
class K2 : AI(), Ann { override val opt: String get() = "z"; override val anns get() = "q" + super.anns }
fun f(a: AI, b: K, c: Ann) = a.anns + b.anns + c.anns + a.isV + b.isV + K2().anns + K2().opt + a.anns.length
fun box() = f(K(), K(), K()).let { if (it == "xxxtruetrueqxz1") "OK" else it }
// FILE: AI.java
public abstract class AI implements Ann { public String getAnns() { return "x"; } public boolean isV() { return true; } }
