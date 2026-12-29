// K2: suspend property 'val coroutineContext: CoroutineContext' can only be accessed from a coroutine or suspend function.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
fun f() = coroutineContext
