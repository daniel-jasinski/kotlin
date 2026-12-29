// K2: null cannot be a value of a non-null type 'String'.
annotation class A(val x: String)
@A(null) fun f() {}
