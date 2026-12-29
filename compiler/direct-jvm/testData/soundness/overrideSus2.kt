// K2: suspend function 'g' cannot override non-suspend function 'fun g(): Unit' defined in 'A'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
interface A { fun g() }
class B : A { override suspend fun g() {} }
