package forms.oq9
@RequiresOptIn annotation class X
@X interface S { operator fun iterator(): Iterator<Int>; operator fun invoke() = 1; operator fun get(i: Int) = i }
@OptIn(X::class) interface K : S
fun f(k: K) { for (i in k) k(); k[1] }
