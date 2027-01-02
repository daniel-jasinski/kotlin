interface Style { val n: Int
 data class Default(override val n: Int = 1) : Style { companion object { val q = 5 } }
 data class Plain(override val n: Int = 2) : Style
 object Obj : Style { override val n = 8 }
 companion object { val Plain: Plain = Plain(); val Default: Int = 6; val Obj: String = "o"; fun inside(): Any = Plain; val num = 3; } }
class Kind { class B; companion object { const val B = 7; var W = 1 }; class W }
private fun result(): String { return "" + (1 + Kind.B) + "${Kind.B}" + listOf(Kind.B) + (Kind.B == 7) + (if (true) Kind.B else 1) }

fun box(): String = result().let { if (it == "87[7]true7") "OK" else it }
