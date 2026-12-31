package forms.nz4
suspend inline fun Pair<Int, Int>.load(s: String, crossinline c: Int.() -> Unit = {}): Int { first.c(); return second }
suspend fun u() = (1 to 2).load("") { }
suspend fun u2() = (1 to 2).load("")
