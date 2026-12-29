// K2: 'operator' modifier is not applicable to function: must not be suspend.
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
suspend fun s() {}
class A { suspend operator fun getValue(a: Any?, b: Any?) = 1 }
fun f() { val x by A() }
