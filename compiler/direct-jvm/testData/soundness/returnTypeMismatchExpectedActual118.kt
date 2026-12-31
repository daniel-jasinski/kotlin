// K2: return type mismatch: expected 'Int', actual 'String'.
fun interface MF { fun a(h: Int): Int }
val m: MF = { "" }
