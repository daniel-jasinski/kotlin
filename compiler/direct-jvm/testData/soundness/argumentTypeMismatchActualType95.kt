// K2: argument type mismatch: actual type is '() -> Unit', but 'Array<out String>' was expected.
fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(vararg x: String) {}
fun t() { gl({}, ::foo) }
