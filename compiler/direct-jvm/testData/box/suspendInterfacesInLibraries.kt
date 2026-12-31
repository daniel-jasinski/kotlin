// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib
fun interface SP<T> { suspend operator fun invoke(): T }
fun interface SQ<A, B> { suspend fun go(a: A, n: Long, b: Int): B }
inline fun <T, R> SP<T>.map(crossinline transform: suspend (T) -> R): SP<R> = SP { transform(invoke()) }
inline fun <T, R> SP<T>.flat(crossinline transform: suspend (T) -> SP<R>): SP<R> = SP { transform(invoke()).invoke() }
inline fun <T> (suspend () -> T).twice(crossinline f: suspend (T, T) -> T): suspend () -> T = { f(invoke(), invoke()) }
inline fun <T, R> plain(v: T, crossinline f: (T) -> R): SP<R> = SP { f(v) }
inline fun <T, R> only(v: T, crossinline f: suspend (T) -> R): SP<R> = SP { f(v) }
inline fun <R> wide(k: Long, crossinline f: suspend (Long, Int) -> R): SQ<Long, List<R>> = SQ { a, n, b -> val r = ArrayList<R>(); for (i in 0..b) r += f(a + n * k, i); r }
inline fun <R> guarded(crossinline f: suspend () -> R, crossinline g: () -> R): SP<R> = SP { try { f() } catch (e: IllegalStateException) { g() } }
inline fun <R> nested(crossinline f: suspend (Int) -> R): SP<SP<R>> = SP { val a = f(1); SP { f(2).also { log.append("$a ") } } }
val log = StringBuilder()

// MODULE: main(lib)
// FILE: main.kt
import lib.*
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
var pending: Continuation<Unit>? = null
suspend fun rest() = suspendCoroutineUninterceptedOrReturn<Unit> { pending = it; COROUTINE_SUSPENDED }
fun box(): String {
    val b: suspend () -> Unit = {
        log.append(SP { 21 }.map { rest(); it * 2 }()).append(" ")
        log.append(SP { 21 }.map { it * 2 }()).append(" ")
        log.append(SP { rest(); 21 }.flat { v -> rest(); SP { v * 2 } }()).append(" ")
        log.append(suspend { 4 }.twice { a, b -> rest(); a + b }()).append(" ")
        log.append(plain("x") { it + 1 }()).append(" ")
        log.append(only("y") { rest(); it + 1 }()).append(" ")
        log.append(only("z") { it + 1 }()).append(" ")
        log.append(wide(3L) { a, i -> if (i == 1) rest(); a + i }.go(5L, 7L, 2)).append(" ")
        log.append(guarded({ rest(); error("no") }) { "caught" }()).append(" ")
        log.append(guarded({ rest(); "fine" }) { "caught" }()).append(" ")
        log.append(nested { rest(); it * 3 }()()).append(" ")
    }
    b.startCoroutine(Continuation(EmptyCoroutineContext) { it.getOrThrow(); log.append("done") })
    while (pending != null) { val p = pending!!; pending = null; p.resume(Unit) }
    return if (log.toString() == "42 42 42 8 x1 y1 z1 [26, 27, 28] caught fine 3 6 done") "OK" else log.toString()
}
