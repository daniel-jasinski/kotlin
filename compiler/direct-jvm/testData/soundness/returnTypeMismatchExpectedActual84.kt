// K2: return type mismatch: expected 'Nothing?', actual 'H? (of fun <H> bar)'.
interface SB<in X> { fun foo(b: () -> X) }
fun <R> s1(b: SB<R>.() -> Unit): R = TODO()
fun <Q> my(b: () -> Q): Q = TODO()
fun <H> bar(w1: H?, w2: H?) { val h1: Any = my { s1 { foo { w1 } } ?: s1 { foo { w2 } } ?: throw RuntimeException() } }
