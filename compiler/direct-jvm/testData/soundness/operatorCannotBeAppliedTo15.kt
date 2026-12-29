// K2: operator '==' cannot be applied to 'Int' and 'Long'.
fun t(b: Boolean, n: Long?): Boolean = (try { 42 } finally {}) == 42L
