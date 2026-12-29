// K2: anonymous suspend functions are prohibited.
infix fun Int.suspend(f: () -> Unit) {}
fun g() { suspend fun() {} }
