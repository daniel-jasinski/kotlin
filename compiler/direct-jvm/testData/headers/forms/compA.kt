package forms.compA
fun interface WC { fun a(x: Int) }
interface WR { companion object { operator fun invoke(c: WC): WR = TODO(); operator fun invoke(s: String?, c: WC): WR = TODO() } }
fun f() = WR.Companion { it + 1 }
fun g() = WR { it + 1 }
fun h() = WR.Companion("") { it + 1 }
