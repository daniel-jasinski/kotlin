// K2: operator '==' cannot be applied to 'Byte' and 'Int'.
fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else 1.toByte()) == 42
