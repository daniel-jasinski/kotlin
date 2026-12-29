// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun f(b: Boolean, c: Boolean) { val x = run { if (b) emptyList() else if (c) listOf("") }; println(x) }
