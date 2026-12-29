// K2: return type mismatch: expected 'Any', actual 'H? (of fun <H> bar)'.
interface B<in X> { fun foo(block: () -> X) }
fun <R> s(b: B<R>.() -> Unit): R = TODO()
fun <H> bar(w: H?) { val h: Any = s { foo { w } } }
