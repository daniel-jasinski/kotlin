// K2: modifier 'suspend' is not applicable to 'getter'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
val x: Int suspend get() = 1
