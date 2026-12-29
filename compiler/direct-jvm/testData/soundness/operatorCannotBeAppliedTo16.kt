// K2: operator '==' cannot be applied to 'Short' and 'Int'.
fun t(b: Boolean, n: Long?): Boolean = (42 ?: 1.toShort()) == 42
