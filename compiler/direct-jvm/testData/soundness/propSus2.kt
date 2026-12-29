// K2: modifier 'suspend' is not applicable to 'top level property with backing field'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend val x = 1
