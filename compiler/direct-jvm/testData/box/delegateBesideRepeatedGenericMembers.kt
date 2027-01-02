interface A<T> { val v: T; fun f(x: T): T }
interface D : A<String> { override val v: String; override fun f(x: String): String }
class I : A<String> { override val v = "i"; override fun f(x: String) = "f" + x }
class E(a: A<String>) : D, A<String> by a
private fun result(): String { val e: A<String> = E(I()); return e.v + e.f("x") + E(I()).f("y") }

fun box(): String = result().let { if (it == "ifxfy") "OK" else it }
