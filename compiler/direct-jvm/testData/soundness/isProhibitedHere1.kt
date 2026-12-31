// K2: 'return' is prohibited here.
fun f(g: ((String) -> Int)?) { val k = g ?: { return }; k("") }
