// K2: argument type mismatch: actual type is 'Array<Int>', but 'IntArray' was expected.
annotation class A(val x: IntArray)
@A(arrayOf(1, 2)) fun f() {}
