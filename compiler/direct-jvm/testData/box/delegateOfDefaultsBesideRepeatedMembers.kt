interface A { fun f(x: Int = 1): Int }
interface D : A { override fun f(x: Int): Int }
class I : A { override fun f(x: Int) = x }
object E : D, A by I()
private fun result(): String { val d: D = E; return "${d.f()}${E.f(2)}" }

fun box(): String = result().let { if (it == "12") "OK" else it }
