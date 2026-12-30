// WITH_STDLIB
// FILE: lib.kt
package lib

// The lambda that a call leaves out is copied as well, and then checks nothing.
fun <A> none(): A = java.util.HashMap<String, A>().get("x") as A
val seen = ArrayList<String>()
inline fun later(crossinline f: (String) -> Unit = { seen.add("later") }): Runnable = Runnable { f(none()) }
inline fun now(f: (String) -> Unit = { seen.add("now") }) { f(none()) }
inline fun number(f: (Int) -> Int = { it + 1 }): Int = f(1)

// FILE: main.kt
import lib.*

fun box(): String {
    later().run()
    now()
    return if (seen.joinToString() == "later, now" && number() == 2) "OK" else "fail: $seen"
}
