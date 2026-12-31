package forms.compC
class WR { object Companion2 { operator fun invoke(c: Int) = 1 } }
fun f() = WR.Companion2(1)
fun g() = java.lang.String.CASE_INSENSITIVE_ORDER
