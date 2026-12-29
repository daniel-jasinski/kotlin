// K2: argument type mismatch: actual type is '() -> Unit', but 'KFunction0<Unit>' was expected.
fun f(x: kotlin.reflect.KFunction0<Unit>) {}
fun g() { f(fun() {}) }
