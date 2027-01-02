interface A { fun f() = "A"; val p: String get() = "pA" }
interface D : A { abstract override fun f(): String; abstract override val p: String }
class I : A
class E(a: A) : D, A by a
private fun result(): String { val d: D = E(I()); return d.f() + d.p }

fun box(): String = result().let { if (it == "ApA") "OK" else it }
