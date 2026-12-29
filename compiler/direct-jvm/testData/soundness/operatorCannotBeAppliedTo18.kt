// K2: operator '==' cannot be applied to 'Int?' and 'Long'.
fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else null) == 42L
