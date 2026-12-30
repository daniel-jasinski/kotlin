// WITH_STDLIB
// FULL_JDK
// FILE: lib.kt
package lib
import java.util.concurrent.CompletableFuture

// Java hands on a null where Kotlin sees none. K2 copies the code of a lambda for a crossinline parameter, so that nothing checks it.
fun <A> none(): A = java.util.HashMap<String, A>().get("x") as A
inline fun <A, B> CompletableFuture<A>.mapTry(crossinline f: (A, Throwable?) -> B): CompletableFuture<B> = handle { a, t: Throwable? -> f(a, t) }
inline fun <A> inRunnable(crossinline f: (A) -> Unit): Runnable = Runnable { f(none()) }
inline fun <A> inLambda(crossinline f: (A) -> Unit): () -> Unit = { f(none()) }
inline fun <A> inObject(crossinline f: (A) -> Unit): Runnable = object : Runnable { override fun run() { f(none()) } }
inline fun <A> onReceiver(crossinline f: A.(A) -> Unit): Runnable = Runnable { none<A>().f(none()) }
inline fun <A> twice(crossinline f: (A) -> Unit): Runnable = inRunnable<A> { f(it) }
inline fun <A> notInlined(noinline f: (A) -> Unit) { f(none()) }
fun <A> ordinary(f: (A) -> Unit) { f(none()) }

// FILE: main.kt
import lib.*
import java.util.concurrent.CompletableFuture

fun refuses(b: () -> Unit): Boolean = try { b(); false } catch (e: NullPointerException) { true }

fun box(): String {
    val seen = ArrayList<String>()
    val failing = CompletableFuture<String>()
    val after = failing.mapTry { _, t -> seen.add("failed ${t?.message}"); 1 }
    failing.completeExceptionally(IllegalStateException("f"))
    if (after.isCompletedExceptionally) return "fail: the lambda did not run"
    inRunnable<String> { seen.add("runnable") }.run()
    inRunnable<String>(fun(s: String) { seen.add("function") }).run()
    inLambda<String> { _ -> seen.add("lambda") }()
    inObject<String> { s: String -> seen.add("object") }.run()
    onReceiver<String> { seen.add("receiver") }.run()
    twice<String> { seen.add("twice") }.run()
    if (compareBy<String> { 1 }.compare(none(), none()) != 0) return "fail: comparator"
    if (seen.joinToString(" ") != "failed f runnable function lambda object receiver twice") return "fail: $seen"
    if (!refuses { notInlined<String> { seen.add("no") } }) return "fail: noinline"
    if (!refuses { ordinary<String> { seen.add("no") } }) return "fail: ordinary"
    return "OK"
}
