// FILE: a2.kt
package a2

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun bar(w: String?) { val h: String = try { s { foo { w } } ?: throw RuntimeException() } catch (t: Throwable) { throw t } }

// FILE: a6.kt
package a6

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?) { val h: Any = s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() }

// FILE: b4.kt
package b4

fun <T : Any> k(a: () -> T?): T = TODO()
interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun bar(w: String?) { val h: Any = s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() }

// FILE: b5.kt
package b5

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?) { val h: H = try { s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() } catch (t: Throwable) { throw t } }

// FILE: b6.kt
package b6

interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?): Any { try { return s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() } catch (t: Throwable) { throw t } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
