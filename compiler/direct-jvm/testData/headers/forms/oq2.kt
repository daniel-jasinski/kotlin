package forms.oq2
@RequiresOptIn annotation class X
@X interface S { val s: Int }
@OptIn(X::class) interface K : S { fun S.z(): Int = 1 }
fun k(k: K) = with(k) { s + this.s }
