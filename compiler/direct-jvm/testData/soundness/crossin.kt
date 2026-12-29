// K2: suspension functions can only be called within coroutine body.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
inline fun ci(crossinline f: () -> Unit) { val r = { f() }; r() }
suspend fun f() { ci { s() } }
