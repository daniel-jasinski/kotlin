// K2: argument type mismatch: actual type is 'KClass<String>', but 'KClass<out Annotation>' was expected.
fun t() { @OptIn(String::class) val x = 1 }
