// K2: property must be initialized or be abstract.
class C(k: Boolean) { val a: String; val b: String
  init { run { if (k) { a = "O"; b = "K" } else { a = "F"; b = "" } }; run { println(a) } } }
fun box() = C(true).let { it.a + it.b }
