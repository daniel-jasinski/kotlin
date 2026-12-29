// K2: return type mismatch: expected 'Unit?', actual 'Int'.
fun <T : Any> h(f: () -> T?): T? = f()
fun f() { val x: Unit? = h { 5 } }
