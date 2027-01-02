interface A { val size: Int; val Int.p: Int; fun f(x: Int): String; fun g() = "A.g"; var w: Int }
interface D : A { override val size: Int; override fun f(x: Int): String; val own: Int; override var w: Int }
interface C : A
class I : C { override val size = 3; override val Int.p get() = this + 1; override fun f(x: Int) = "f$x"; override var w = 1 }
fun make(c: C): D = object : D, C by c { override val own = 4 }
private fun result(): String { val d = make(I()); val a: A = d; d.w = 8; return "${d.size}${a.size}${d.f(2)}${a.f(3)}${d.own}${a.g()}${with(a) { 5.p }}${d.w}" + d.javaClass.declaredMethods.map { it.name + it.returnType + it.isBridge }.sorted() }

fun box(): String = result().let { if (it == "33f2f34A.g68[fclass java.lang.Stringfalse, gclass java.lang.Stringfalse, getOwnintfalse, getPintfalse, getSizeintfalse, getWintfalse, setWvoidfalse]") "OK" else it }
