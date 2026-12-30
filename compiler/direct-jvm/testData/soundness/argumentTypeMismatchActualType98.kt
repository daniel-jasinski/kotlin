// K2: argument type mismatch: actual type is 'Unit', but 'Long' was expected.
fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun <X> select(x: X, y: Long): X = x
fun test() { val r = build l1@{ emit("1"); build l2@{ emit(1); select(this@l1.get(), get()) } } }
