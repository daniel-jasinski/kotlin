// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib

// Whoever inlines these functions computes the frames anew, and knows two classes to have only Any in common.
sealed class Shape { fun name() = this::class.java.simpleName!! }
class Dot : Shape()
class Line : Shape()
interface Round
class Disc : Shape(), Round
class Ring : Shape(), Round
fun nameOf(s: Shape) = s.name()

inline fun byIf(c: Boolean, f: () -> Unit): Shape { f(); return if (c) Dot() else Line() }
inline fun byWhen(n: Int, f: () -> Unit): Shape { f(); return when (n) { 1 -> Dot(); 2 -> Line(); else -> Disc() } }
inline fun byTry(f: () -> Dot): Shape = try { f() } catch (e: IllegalStateException) { Line() }
inline fun byFinally(c: Boolean, f: () -> Unit): Shape = try { if (c) Dot() else Line() } finally { f() }
inline fun byElvis(d: Dot?, f: () -> Unit): Shape { f(); return d ?: Line() }
inline fun byReturn(c: Boolean, f: () -> Unit): Shape { f(); if (c) return Dot(); return Line() }
inline fun byLambda(c: Boolean, f: () -> Line): Shape = if (c) f() else Dot()
inline fun byRun(c: Boolean, f: () -> Unit): Shape = run { f(); if (c) return@run Dot(); Line() }
inline fun assigned(c: Boolean, f: () -> Unit): String { var x: Shape = Dot(); f(); if (c) x = Line(); return x.name() }
inline fun assignedLater(c: Boolean, f: () -> Unit): String { val x: Shape; if (c) x = Line() else x = Dot(); f(); return x.name() }
inline fun looped(n: Int, f: () -> Unit): String { var x: Shape = Dot(); var i = 0; while (i < n) { x = Line(); f(); i++ }; return x.name() }
inline fun argument(c: Boolean, f: () -> Unit): String { f(); return nameOf(if (c) Dot() else Line()) }
inline fun receiver(c: Boolean, f: () -> Unit): String { f(); return (if (c) Disc() else Ring()).name() }
inline fun number(c: Boolean, f: () -> Unit): Number { f(); return if (c) 1 else 2L }
inline fun numberOf(i: Int, l: Long, c: Boolean, f: () -> Unit): Number { f(); return if (c) i else l }
inline fun array(c: Boolean, f: () -> Unit): Array<out Shape> { f(); return if (c) arrayOf(Dot()) else arrayOf(Line()) }
inline fun failure(c: Boolean, f: () -> Unit): Throwable { f(); return if (c) IllegalStateException("s") else Error("e") }
inline fun <S : Shape> generic(c: Boolean, s: S, f: () -> Unit): Shape { f(); return if (c) s else Line() }
inline fun nullable(c: Boolean, f: () -> Unit): Shape? { f(); return if (c) Dot() else null }
inline fun inClosure(c: Boolean, crossinline f: () -> Unit): () -> Shape = { f(); if (c) Dot() else Line() }
inline fun inObject(crossinline f: () -> Unit) = object : (Boolean) -> Shape { override fun invoke(c: Boolean): Shape { f(); return if (c) Dot() else Line() } }
suspend inline fun suspended(c: Boolean, f: suspend () -> Unit): Shape { val s: Shape = if (c) Dot() else Line(); f(); return s }

sealed class Attempt<out A> {
    companion object {
        inline operator fun <A> invoke(f: () -> A): Attempt<A> = try { Done(f()) } catch (e: Throwable) { Failed(e) }
    }
}
data class Done<out A>(val value: A) : Attempt<A>()
data class Failed(val by: Throwable) : Attempt<Nothing>()

// MODULE: main(lib)
// FILE: main.kt
import lib.*
import kotlin.coroutines.*

fun attempt(n: Int): Attempt<Int> = Attempt { if (n > 0) n else throw IllegalArgumentException("n") }
fun shape(c: Boolean): Shape = byIf(c) { print("") }
fun number(c: Boolean): Number = number(c) { print("") }

fun box(): String {
    val seen = StringBuilder()
    var n = 0
    fun see(x: Any?) { seen.append(if (x is Shape) x.name() else x).append(' ') }
    for (c in listOf(true, false)) {
        see(shape(c)); see(byWhen(if (c) 1 else 2) { n++ }); see(byWhen(3) { n++ })
        see(byTry { if (c) Dot() else throw IllegalStateException() }); see(byFinally(c) { n++ })
        see(byElvis(if (c) Dot() else null) { n++ }); see(byReturn(c) { n++ }); see(byLambda(c) { Line() }); see(byRun(c) { n++ })
        see(assigned(c) { n++ }); see(assignedLater(c) { n++ }); see(looped(if (c) 1 else 0) { n++ })
        see(argument(c) { n++ }); see(receiver(c) { n++ }); see(number(c)); see(numberOf(3, 4L, c) { n++ })
        see(array(c) { n++ }[0]); see(failure(c) { n++ }.message); see(generic(c, Ring()) { n++ }); see(nullable(c) { n++ })
        see(inClosure(c) { n++ }()); see(inObject { n++ }(c))
        suspend { suspended(c) { n++ } }.startCoroutine(Continuation(EmptyCoroutineContext) { see(it.getOrThrow()) })
        seen.append('\n')
    }
    val wanted = "Dot Dot Disc Dot Dot Dot Dot Line Dot Line Line Line Dot Disc 1 3 Dot s Ring Dot Dot Dot Dot \n" +
        "Line Line Disc Line Line Line Line Dot Line Dot Dot Dot Line Ring 2 4 Line e Line null Line Line Line \n"
    if (seen.toString() != wanted) return "fail: $seen"
    if (attempt(1) != Done(1) || (attempt(0) as Failed).by.message != "n") return "fail: attempts"
    return if (n == 37) "OK" else "fail: $n"
}
