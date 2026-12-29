// K2: 'operator' modifier is not applicable to function: must have a single value parameter.
fun f() { operator fun Int.plus(x: Int, y: Int) = 1 }
