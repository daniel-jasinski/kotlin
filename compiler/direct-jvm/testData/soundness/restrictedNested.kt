// K2: restricted suspending functions can invoke member or extension suspending functions only on their restricted coroutine scope.
fun f() = sequence<Int> { val g: suspend () -> Unit = { yield(2) }; }
