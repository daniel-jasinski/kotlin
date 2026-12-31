// K2: cannot infer type for type parameter 'E'. Specify it explicitly.
fun a(b: Boolean) = if (b) null else buildList { add("") }
