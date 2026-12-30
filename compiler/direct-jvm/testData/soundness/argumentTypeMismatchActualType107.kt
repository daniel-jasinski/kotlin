// K2: argument type mismatch: actual type is 'Int', but 'Unit' was expected.
fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun h(f: () -> Unit) {}
fun test(b: String?) { h { b?.let { build { emit(1) } } } }
