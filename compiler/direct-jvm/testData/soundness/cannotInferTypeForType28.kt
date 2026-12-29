// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> m(): T = TODO()
fun f() { val x = "${m()}" }
