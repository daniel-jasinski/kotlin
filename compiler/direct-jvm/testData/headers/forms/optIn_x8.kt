package forms.optIn_x8
@RequiresOptIn annotation class X
@X class Z
class A { class X }
@OptIn(X::class) fun f() { println(Z()) }
@X fun g() = Z()
@OptIn(X::class) val p = Z().toString()
