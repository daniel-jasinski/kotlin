// K2: initializer type mismatch: expected 'String', actual 'Int'.
fun u(x: Any?): Int = 1
fun t(): String { val x: String = u(TODO()); return x }
