// K2: modifier 'suspend' is not applicable to 'non-functional type'.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
fun f(x: suspend Int) {}
