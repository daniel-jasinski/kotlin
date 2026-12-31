// K2: null cannot be a value of a non-null type 'CapturedType(out String?)'.
fun f(c: MutableList<out String?>) { c.add(null); c[0] = null }
