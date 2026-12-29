// K2: suspension functions can only be called within coroutine body.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend fun f() { val x by lazy { s() } }
