// WITH_STDLIB
val log = StringBuilder()
fun say(x: Any?) { log.append(x).append(' ') }

inline fun first(a: Int, f: (Int) -> Unit = { say("default$it$a") }, g: () -> Int) { f(a); say(g()) }
inline fun twice(a: Int, f: (Int) -> Unit = { say("twice$it") }) { f(a); f(a + 1) }

class A(val n: Int) {
    inline fun m(a: Int, f: A.() -> Int = { n + a }): Int = f() + a
    inline fun k(f: (String) -> String = { it + n }, noinline g: () -> Int = { n * 2 }) = f("k") + g()
}

inline fun <reified T> kind(x: Any, f: (Any) -> String = { if (it is T) "yes" else "no" + T::class.simpleName }) = f(x)
inline fun later(crossinline f: () -> Int = { 7 }): () -> Int = { f() + 1 }
inline fun inner(f: (Int) -> Int = { it * 3 }) = f(5)
inline fun outer(f: (Int) -> Int = { it * 2 }) = inner(f)
inline fun captured(f: () -> Int = { var c = 0; val r = { c++ }; r(); r(); c }) = f()

fun box(): String {
    first(1) { 2 }
    first(1, { say("own$it") }) { 3 }
    twice(4)
    twice(5) { say(it) }
    say(A(3).m(1))
    say(A(3).m(1) { n })
    say(A(4).k())
    say(A(4).k({ "x" }))
    say(A(4).k(g = { 1 }))
    say(kind<String>("a"))
    say(kind<Int>("a"))
    say(later()())
    say(later { 9 }())
    say(outer())
    say(outer { it })
    say(inner())
    say(captured())
    val expected = "default11 2 own1 3 twice4 twice5 5 6 5 4 k48 x8 k41 yes noInt 8 10 10 5 15 2 "
    return if (log.toString() == expected) "OK" else log.toString()
}
