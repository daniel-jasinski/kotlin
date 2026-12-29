// K2: argument type mismatch: actual type is 'KClass<String>', but 'KClass<out Annotation>' was expected.
@file:OptIn(String::class)
fun t() = 1
