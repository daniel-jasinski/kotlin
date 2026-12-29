// K2: the 's' suspension point is inside a critical section.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend fun f() { synchronized("") { s(); s() } }
