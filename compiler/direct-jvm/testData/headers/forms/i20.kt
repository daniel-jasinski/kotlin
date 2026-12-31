package forms.i20
fun interface MF { fun a(h: Int): Int }
class C(val x: Int) { val m: MF = { it + x }; fun g(y: Int): MF = { it + x + y } }
