package forms.na3
interface Loc { fun s(): String }
interface I { val l: Loc; fun m(c: Int): String?; val g: (Int.() -> String?)? }
class C(override val g: (Int.() -> String?)?, override val l: Loc) : I {
    override fun m(c: Int) = (g ?: { l.s() }).invoke(c)
}
