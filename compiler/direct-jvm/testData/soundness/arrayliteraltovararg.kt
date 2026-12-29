// K2: argument type mismatch: actual type is 'Array<Int>', but 'Int' was expected.
annotation class A(vararg val x: Int)
@A([1, 2]) fun f() {}
