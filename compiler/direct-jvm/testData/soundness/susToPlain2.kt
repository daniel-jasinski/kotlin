// K2: argument type mismatch: actual type is 'suspend () -> Unit', but '() -> Unit' was expected.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
fun h(f: () -> Unit) {}
fun f(x: suspend () -> Unit) { h(x) }
