// K2: returns are prohibited in functions with expression body and without explicit return type. Use block body '{...}' or add an explicit retu...
class Ctx { fun ar(s: String) = s.toList() }
fun f(b: StringBuilder, s: String) = with(Ctx()) { val a = ar(s); if (a.isEmpty()) return; b.append(a[0]); if (a.size > 5) return@with; b.append(a[1]); }
fun box(): String { val b = StringBuilder(); f(b, "OK"); f(b, ""); return b.toString() }
