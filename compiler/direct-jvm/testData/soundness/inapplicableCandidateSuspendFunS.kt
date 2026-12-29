// K2: inapplicable candidate(s): suspend fun s(): Unit
suspend fun s() {}
fun t(f: () -> Unit) {}
fun f() { t(::s) }
