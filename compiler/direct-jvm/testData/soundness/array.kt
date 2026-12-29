// K2: redeclaration:
annotation class A(val x: IntArray)
@A([1, 2]) fun f() {}
annotation class A(val x: IntArray)
@A(arrayOf(1, 2)) fun f() {}
annotation class A(vararg val x: Int)
@A([1, 2]) fun f() {}
