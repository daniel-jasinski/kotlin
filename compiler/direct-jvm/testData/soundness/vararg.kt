// K2: redeclaration:
annotation class A(vararg val x: Int, val s: String)
@A(1, 2, s = "a") fun f() {}
annotation class A(vararg val x: Int, val s: String)
@A(s = "a") fun f() {}
annotation class A(vararg val x: UIntArray)
