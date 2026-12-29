// K2: suspend function call in default parameter value is unsupported.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend fun f(x: Unit = s()) {}
