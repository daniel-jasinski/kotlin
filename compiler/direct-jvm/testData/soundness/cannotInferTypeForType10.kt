// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun f(a: Boolean) { val c = run { if (a) return@run emptyList(); "" }; println(c) }
