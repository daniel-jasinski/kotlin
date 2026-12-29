// K2: argument type mismatch: actual type is 'KClass<String>', but 'KClass<out Throwable>' was expected.
@Throws(String::class)
fun t() = 1
