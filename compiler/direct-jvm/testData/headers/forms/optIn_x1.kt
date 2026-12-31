package forms.optIn_x1
@RequiresOptIn annotation class X
@X class Z
class A { class X }
fun z() { @OptIn(X::class) println(Z()) }
