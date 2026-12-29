// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun f(a: Boolean) { val c = l@{ if (a) return@l emptyList(); throw Error() } }
