package forms.oi15
@RequiresOptIn annotation class E1
@E1 class X { fun q() = 1 }
class P(val z: Int)
@OptIn(E1::class) fun mk(): X = X()
@E1 fun own(): Int = 1
fun f(b: Boolean) { val a = if (b) { @OptIn(E1::class) mk() } else 1 }
