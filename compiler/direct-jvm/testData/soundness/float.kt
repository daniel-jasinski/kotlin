// K2: argument type mismatch: actual type is 'Double', but 'Float' was expected.
annotation class A(val x: Float)
@A(1.0) fun f() {}
