// K2: cannot check for instance of erased type 'suspend () -> Unit'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
fun f(x: Any) = x is suspend () -> Unit
