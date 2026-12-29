// K2: non-suspend function 'g' cannot override suspend function 'suspend fun g(): Unit' defined in 'A'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
interface A { suspend fun g() }
class B : A { override fun g() {} }
