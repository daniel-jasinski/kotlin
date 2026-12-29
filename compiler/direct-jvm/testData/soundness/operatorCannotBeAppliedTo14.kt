// K2: operator '!=' cannot be applied to 'Long' and 'Int'.
fun t(b: Boolean, n: Long?): Boolean = (when { b -> 42; else -> 1L }) != 42
