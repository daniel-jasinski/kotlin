// K2: argument type mismatch: actual type is 'String', but 'Int' was expected.
annotation class A(val x: Int)
@A("a") fun f() {}
