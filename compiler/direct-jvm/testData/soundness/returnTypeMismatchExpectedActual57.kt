// K2: return type mismatch: expected 'Nothing?', actual 'H? (of fun <H : Any> bar)'.
interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H : Any> bar(w: H?) { val h: Any = try { s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() } catch (t: Throwable) { throw t } }
