package forms.k11
fun interface MF { fun a(h: Int): Int }
class A(var x: MF); fun f(a: A?) { a?.x = { it } }
