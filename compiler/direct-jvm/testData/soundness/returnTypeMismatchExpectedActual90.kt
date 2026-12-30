// K2: return type mismatch: expected 'String', actual 'Int'.
fun u(x: Any?): Int = 1
fun t() { val r: () -> String = { u(TODO()) } }
