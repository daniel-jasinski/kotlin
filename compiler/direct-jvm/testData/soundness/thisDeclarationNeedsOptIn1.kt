// K2: this declaration needs opt-in. Its usage must be marked with '@E1' or '@OptIn(E1::class)'
@RequiresOptIn annotation class E1
@E1 class X { fun q() = 1 }
class P(val z: Int)
@OptIn(E1::class) fun mk(): X = X()
@E1 fun own(): Int = 1
fun f() { @OptIn(E1::class) var a = 1; a = mk().q() }
