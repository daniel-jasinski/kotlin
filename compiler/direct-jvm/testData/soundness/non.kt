// K2: only 'const val' can be used in constant expressions.
annotation class A(val x: Int)
val y = 1
@A(y) fun f() {}
