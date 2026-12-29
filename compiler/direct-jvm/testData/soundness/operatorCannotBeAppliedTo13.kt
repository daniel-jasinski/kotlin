// K2: operator '==' cannot be applied to 'Long' and 'Int'.
fun t(b: Boolean, n: Long?): Boolean = (if (b) 1L else 42) == 42
