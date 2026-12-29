// K2: opt-in requirement marker annotation cannot be used on parameter.
@RequiresOptIn annotation class M
fun f(@M x: Int) = x
