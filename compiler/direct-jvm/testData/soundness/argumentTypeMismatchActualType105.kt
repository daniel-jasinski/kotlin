// K2: argument type mismatch: actual type is 'Int', but 'Unit' was expected.
fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun test(b: Boolean): Unit = build { emit(1) }
