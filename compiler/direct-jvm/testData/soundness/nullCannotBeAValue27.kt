// K2: null cannot be a value of a non-null type 'CapturedType(out String?)'.
fun f(c: Array<out String?>) { c[0] = null; c.set(0, null) }
