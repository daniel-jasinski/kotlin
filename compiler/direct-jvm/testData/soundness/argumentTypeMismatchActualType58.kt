// K2: argument type mismatch: actual type is 'String', but 'Array<out String>' was expected.
annotation class A(vararg val s: String)
@A(s = "a") class C
