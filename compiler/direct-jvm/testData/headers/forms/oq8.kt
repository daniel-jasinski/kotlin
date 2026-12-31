package forms.oq8
@RequiresOptIn annotation class X
@X open class S { fun me() = 2; var v = 3 }
@OptIn(X::class) class K : S()
fun f(k: K) { k.v = 3; k.v++; k.run { v = 4 } }
