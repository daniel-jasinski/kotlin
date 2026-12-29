// K2: operator '!=' cannot be applied to 'Long' and 'Int'.
fun t(b: Boolean, n: Long?): Boolean = (42 ?: 1L) != 42
