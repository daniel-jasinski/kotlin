// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun f(y: Any?): List<String> = (y ?: emptyList()) as List<String>
