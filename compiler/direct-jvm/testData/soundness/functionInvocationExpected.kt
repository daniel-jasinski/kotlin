// K2: function invocation 'test()' expected.
fun test() = 1
fun f(q: Any): Any { val test = when (q) { is Int -> test; else -> 1 }; return test }
