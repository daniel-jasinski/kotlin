// K2: restricted suspending functions can invoke member or extension suspending functions only on their restricted coroutine scope.
fun t() = sequence { yield(1); kotlin.coroutines.suspendCoroutine<Unit> { } }
