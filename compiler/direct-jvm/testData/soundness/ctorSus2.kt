// K2: modifier 'suspend' is not applicable to 'constructor'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
class A { suspend constructor() }
