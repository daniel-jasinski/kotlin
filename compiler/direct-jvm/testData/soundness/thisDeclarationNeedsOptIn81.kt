// K2: this declaration needs opt-in. Its usage must be marked with '@X' or '@OptIn(X::class)'
@RequiresOptIn annotation class X
@X interface S { val s: Int; fun me(): S }
@OptIn(X::class) interface K : S { override fun me(): K }
fun z(k: K) { @OptIn(X::class) val y: S = k; if (y is K) y.s }
