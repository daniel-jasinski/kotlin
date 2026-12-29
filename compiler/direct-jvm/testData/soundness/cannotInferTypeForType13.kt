// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> materialize(): T = TODO()
fun f() { val c = l@{ return@l materialize() } }
