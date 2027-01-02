// K2: 'val v: Any' defined in 'E' clashes with 'val v: String' defined in 'D' from delegation: property types are incompatible.
interface A { val v: Any; fun f(): Any }
interface D : A { override val v: String; override fun f(): String }
class I : A { override val v = "i"; override fun f() = "f" }
class E(a: A) : D, A by a
fun box() = E(I()).v
