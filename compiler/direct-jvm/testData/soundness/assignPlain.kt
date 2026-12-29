// K2: suspend function 'suspend fun s(): Unit' can only be called from a coroutine or another suspend function.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
val g: () -> Unit = { s() }
