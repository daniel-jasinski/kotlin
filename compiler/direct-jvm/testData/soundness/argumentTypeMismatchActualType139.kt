// K2: argument type mismatch: actual type is '() -> Int', but 'KFunction0<Int>' was expected.
fun aT(a: kotlin.reflect.KFunction0<Int>) = 2
fun f() = aT { 1 }
