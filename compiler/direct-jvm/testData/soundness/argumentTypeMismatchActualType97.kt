// K2: argument type mismatch: actual type is '() -> Unit', but 'Array<out () -> Unit>' was expected.
fun <T> gl(r: T, b: (T) -> Unit) {}
fun foo(vararg x: () -> Unit) {}
fun t() { gl({}, ::foo) }
