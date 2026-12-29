// K2: redeclaration:
annotation class B
annotation class A(val b: B)
@A(@B) fun f() {}
annotation class B(val i: Int)
annotation class A(val b: B)
@A(B(1)) fun f() {}
annotation class B(val i: Int)
annotation class A(val b: Array<B>)
@A([B(1), B(2)]) fun f() {}
