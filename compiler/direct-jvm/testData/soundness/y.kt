// K2: return type mismatch: expected 'Int', actual 'Unit'.
fun <T> g(f: () -> T): T = f()
fun f(): Int { var x = 1; return g { @Suppress("a")
x = 2 } }
