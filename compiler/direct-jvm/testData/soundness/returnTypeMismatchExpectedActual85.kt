// K2: return type mismatch: expected 'Int?', actual 'String?'.
interface SB<in X> { fun foo(b: () -> X) }
fun <R> s1(b: SB<R>.() -> Unit): R = TODO()
fun <Q> my(b: () -> Q): Q = TODO()
fun bar(w1: String?) { val h1: Any = my { s1 { foo { w1 } } ?: 1 } }
