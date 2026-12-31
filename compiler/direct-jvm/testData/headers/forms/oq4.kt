package forms.oq4
@RequiresOptIn annotation class X
@X open class S { val s = 1; fun me() = 2 }
@OptIn(X::class) class K : S() { fun u() = me() + s + super.me() }
class L { fun u(k: K) = k.me() }
