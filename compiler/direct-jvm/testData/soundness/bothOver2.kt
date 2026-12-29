// K2: conflicting overloads:
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend fun g() {}
fun g() {}
