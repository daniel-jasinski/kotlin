// K2: initializer type mismatch: expected 'Long', actual 'Unit'.
fun <R1> build(block: TI<R1>.() -> Unit): R1 = TODO()
interface TI<R> { fun emit(r: R); fun get(): R }
fun test() { val r = build l1@{ emit("1"); if (true) { build l2@{ emit(1); val z: Long = get() } } } }
