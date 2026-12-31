package forms.optIn_y6
@RequiresOptIn annotation class X
@X class Z
@X class A { class X; companion object { fun f() = Z() } }
@OptIn(X::class) object O { class X; val z = Z().hashCode() }
