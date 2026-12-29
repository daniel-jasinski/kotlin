// K2: return type mismatch: expected 'Nothing?', actual 'String?'.
interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun bar(w: String?) { val h: Any = try { s { foo { w } } ?: s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException() } catch (t: Throwable) { throw t } }
