// K2: return type mismatch: expected 'String', actual 'Unit'.
class C<T> { fun put(t: T) {} }
fun <T> mk(f: C<T>.() -> T): T = TODO()
fun t() { val r = mk<String> { put(TODO()) } }
