// K2: Unexpected tokens (use ';' to separate expressions on the same line).
@RequiresOptIn annotation class E1
@E1 class X { fun q() = 1 }
class P(val z: Int)
@OptIn(E1::class) fun mk(): X = X()
@E1 fun own(): Int = 1
fun f() { @OptIn(E1::class) fun g() = mk().q(); g() }
