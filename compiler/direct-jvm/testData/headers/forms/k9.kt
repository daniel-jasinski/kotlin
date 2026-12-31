package forms.k9
fun interface MF { fun a(h: Int): Int }
fun f(b: Boolean): MF = if (b) ({ it }) else MF { 1 }
fun g(b: Boolean): MF { if (b) return { it }; return when { !b -> { { it } }; else -> { x -> x } } }
