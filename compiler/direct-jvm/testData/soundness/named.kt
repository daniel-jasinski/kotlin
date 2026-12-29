// K2: redeclaration:
annotation class A(vararg val x: Int)
@A(x = [1, 2]) fun f() {}
annotation class A(vararg val x: Int)
@A(x = 1) fun f() {}
