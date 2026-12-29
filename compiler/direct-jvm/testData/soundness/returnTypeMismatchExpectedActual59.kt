// K2: return type mismatch: expected 'Nothing?', actual 'String?'.
interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun bar(w: String?, c: Boolean) { val h: Any = if (c) (s { foo { w } } ?: s { foo { w } } ?: throw RuntimeException()) else throw RuntimeException() }
