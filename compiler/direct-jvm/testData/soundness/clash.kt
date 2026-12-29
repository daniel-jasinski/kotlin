// K2: platform declaration clash: The following declarations have the same JVM signature (f(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;):
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
suspend fun f(x: Int) {}
fun f(x: Int, c: Continuation<Unit>): Any? = null
