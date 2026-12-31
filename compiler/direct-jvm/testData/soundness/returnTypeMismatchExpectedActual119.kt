// K2: return type mismatch: expected 'MF', actual 'Any'.
fun interface MF { fun a(h: Int): Int }
fun f(b: Boolean): MF = if (b) Int::inc else MF { 1 }
