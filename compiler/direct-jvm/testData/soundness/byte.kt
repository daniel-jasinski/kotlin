// K2: argument type mismatch: actual type is 'Int', but 'Byte' was expected.
annotation class A(val x: Byte)
@A(300) fun f() {}
