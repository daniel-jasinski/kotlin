// K2: this annotation is not applicable to target 'value parameter'. Applicable targets: class, function, property,
fun f(@Deprecated("x", level = DeprecationLevel.ERROR) a: Int) = 1
