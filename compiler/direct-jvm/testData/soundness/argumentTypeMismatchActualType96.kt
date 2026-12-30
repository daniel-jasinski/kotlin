// K2: argument type mismatch: actual type is '() -> Unit', but 'Array<out Any>' was expected.
fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(vararg x: Any) {}
fun t() { gl({}, ::foo) }
