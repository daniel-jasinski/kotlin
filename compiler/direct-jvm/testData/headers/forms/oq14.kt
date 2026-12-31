package forms.oq14
@RequiresOptIn annotation class X
@X interface S { val s: Int; fun me(): S }
@OptIn(X::class) interface K : S
fun z(k: K) { @OptIn(X::class) val y: S = k; k.run { s }; k.apply { @OptIn(X::class) me() }.s }
