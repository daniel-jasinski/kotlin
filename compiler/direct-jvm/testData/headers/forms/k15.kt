package forms.k15
fun interface MF { fun a(h: Int): Int }
class B(m: MF = { it }); class C : I { override val m: MF = { it }; override fun g(): MF = { it } }
interface I { val m: MF; fun g(): MF }
