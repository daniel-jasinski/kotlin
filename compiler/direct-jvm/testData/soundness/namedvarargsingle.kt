// K2: argument type mismatch: actual type is 'Int', but 'IntArray' was expected.
annotation class A(vararg val x: Int)
@A(x = 1) fun f() {}
