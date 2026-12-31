package forms.oq11
@RequiresOptIn annotation class X
@X interface S<T> { val s: T; fun f(): T; fun g(t: T) }
@OptIn(X::class) interface K<A> : S<List<A>>
@X class Z
fun k(k: K<Int>) = k.s.size + k.f().size
fun z() { @OptIn(X::class) println(Z()) }
