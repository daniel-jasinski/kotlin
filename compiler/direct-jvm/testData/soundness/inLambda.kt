// K2: suspend function 'suspend fun s(): Unit' can only be called from a coroutine or another suspend function.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
fun f() { val g = { s() } }
