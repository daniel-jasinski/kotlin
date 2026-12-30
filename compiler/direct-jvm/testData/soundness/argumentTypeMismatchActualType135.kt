// K2: argument type mismatch: actual type is 'suspend (Int, ??? (Unknown type for value parameter b)) -> String', but 'suspend (Int) -> String'...
// FILE: h.kt
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: main.kt
fun f(d: D) = 1
fun main() { f { a, b -> "" } }
