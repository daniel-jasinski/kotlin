// K2: restricted suspending functions can invoke member or extension suspending functions only on their restricted coroutine scope.
@kotlin.coroutines.RestrictsSuspension class R { suspend fun y() {} }
suspend fun o() {}
fun b(f: suspend R.() -> Unit) {}
fun t() { b { o() } }
