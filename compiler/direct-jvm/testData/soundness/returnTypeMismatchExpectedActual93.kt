// K2: return type mismatch: expected 'String', actual 'Int'.
class C<T> { fun put(t: T): Int = 1 }
fun <T> mk(f: C<T>.() -> T): T = TODO()
fun t() { val r = mk<String> { put(return) } }
