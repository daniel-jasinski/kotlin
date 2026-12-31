package forms.oq5
@RequiresOptIn annotation class X
@X open class S { fun me() = 2 }
@OptIn(X::class) object K : S()
fun f() = K.me()
