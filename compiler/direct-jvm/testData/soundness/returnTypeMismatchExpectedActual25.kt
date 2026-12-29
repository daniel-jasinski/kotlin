// K2: return type mismatch: expected 'String', actual 'Int'.
fun interface G { fun given(x: Int): String }
class H { fun run(dsl: G): Int = 1 }
fun f(): String = H().run { "OK" }
