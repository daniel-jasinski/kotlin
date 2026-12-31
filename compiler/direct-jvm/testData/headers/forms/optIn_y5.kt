package forms.optIn_y5
@RequiresOptIn annotation class X
@X interface S<T> { fun f(): T }
class A { class X }
@OptIn(X::class) interface K<A> : S<List<A>>
