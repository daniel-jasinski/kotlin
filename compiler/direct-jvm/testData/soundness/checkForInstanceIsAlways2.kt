// K2: check for instance is always 'false'.
interface B { fun b() = true }
fun f(a: Int?) { if (a is B) a.b() }
fun box(): String { f(1); return "OK" }
