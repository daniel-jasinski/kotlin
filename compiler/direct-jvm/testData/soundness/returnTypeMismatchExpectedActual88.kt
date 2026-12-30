// K2: return type mismatch: expected 'String', actual 'Unit'.
fun u(x: Any?) {}
fun <T> m(f: () -> T): T = f()
fun t() { val r = m<String> { u(TODO()) } }
