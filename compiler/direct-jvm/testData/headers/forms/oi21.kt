package forms.oi21
@RequiresOptIn annotation class E1
@E1 class X { fun q() = 1 }
class P(val z: Int)
@OptIn(E1::class) fun mk(): X = X()
@E1 fun own(): Int = 1
@OptIn(E1::class) fun f(b: Boolean) { run { mk().q() } }
