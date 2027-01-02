interface Style { val n: Int
 data class Default(override val n: Int = 1) : Style { companion object { val q = 5 } }
 data class Plain(override val n: Int = 2) : Style
 object Obj : Style { override val n = 8 }
 companion object { val Plain: Plain = Plain(); val Default: Int = 6; val Obj: String = "o"; fun inside(): Any = Plain; val num = 3; } }
class Kind { class B; companion object { const val B = 7; var W = 1 }; class W }
private fun result(): String { return when (Kind.B) { 7 -> "seven"; else -> "no" } + when (7) { Kind.B -> "y"; else -> "n" } }

fun box(): String = result().let { if (it == "seveny") "OK" else it }
