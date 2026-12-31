package forms.optIn_x5
@RequiresOptIn annotation class X
@X class Z
@OptIn(X::class) class A { class X;  fun f() = println(Z()) }
