interface Style {
    val n: Int
    data class Default(override val n: Int = 1) : Style { companion object { fun hidden() = "companion of the class" } }
    data class Plain(override val n: Int = 2) : Style
    class Made(override val n: Int) : Style
    companion object {
        val Plain: Plain = Plain()
        val Made: Made = Made(3)
        fun own(): String = "own " + Plain.n + Made.n
    }
}
class Outer { class Inner { fun f() = "inner" }; companion object { val Inner = "text" } }
enum class Kind { A; class B; companion object { val B = 7 } }
data class Use(val style: Style = Style.Plain)
private fun result(): String {
    val a = Style.Plain
    val b: Style = Style.Made
    return "${Use().style} ${a.n} ${b.n} ${Style.own()} ${Outer.Inner} ${Kind.B} ${Style.Plain(5).n}" + listOf(Style.Plain, Style.Made).map { it.n }
}

fun box(): String = result().let { if (it == "Plain(n=2) 2 3 own 23 text 7 5[2, 3]") "OK" else it }
