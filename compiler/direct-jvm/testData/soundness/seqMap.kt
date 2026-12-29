// K2: suspension functions can only be called within coroutine body.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend fun f() = sequenceOf(1).map { s(); it }
