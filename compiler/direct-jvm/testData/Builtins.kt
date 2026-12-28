package sample.order

fun Long.inc(): Long = this
fun Int.dec(): Int = this
fun increment(value: Long): Long = value.inc()
fun decrement(value: Int): Int = value.dec()
fun decrementLong(value: Long): Long = value.dec()
fun incrementInt(value: Int): Int = value.inc()
