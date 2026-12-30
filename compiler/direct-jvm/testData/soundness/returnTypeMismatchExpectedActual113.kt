// K2: return type mismatch: expected 'String', actual 'String?'.
// FILE: P.java
public class P { Object v; public P(Object v) { this.v = v; } @SuppressWarnings("unchecked") public <T> T getValueAs() { return (T) v; } }
// FILE: main.kt
class E<T>(val m: (P?, Int) -> T)
val e: E<String> = E(m = { p, _ -> when { p?.getValueAs<String>() != null -> p.getValueAs<String>(); else -> p?.getValueAs() } })
fun main() { println(e.m(P("x"), 1)); println(e.m(null, 1)) }
