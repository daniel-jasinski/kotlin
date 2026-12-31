package forms.compB
class WR { companion object { operator fun invoke(c: Int) = 1 } }
fun f() = WR.Companion(1)
