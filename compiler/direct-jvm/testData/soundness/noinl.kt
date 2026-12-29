// K2: suspension functions can only be called within coroutine body.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
inline fun ni(noinline f: () -> Unit) { f() }
suspend fun f() { ni { s() } }
