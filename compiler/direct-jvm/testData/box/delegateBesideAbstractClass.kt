interface A { fun f(): String }
abstract class D : A { abstract override fun f(): String }
class I : A { override fun f() = "f" }
class E(a: A) : D(), A by a
private fun result(): String { val d: D = E(I()); return d.f() }

fun box(): String = result().let { if (it == "f") "OK" else it }
