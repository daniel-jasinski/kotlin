// K2: restricted suspending functions can invoke member or extension suspending functions only on their restricted coroutine scope.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
fun f() = sequence<Int> { val g: suspend () -> Unit = { yield(2) }; }
