package forms.k10
fun interface MF { fun a(h: Int): Int }
class A(var x: MF); operator fun MF.plus(m: MF) = m; operator fun MF.invoke() = 1
fun f(a: A, m: MF) { a.x = { it }; a.x += m; }
