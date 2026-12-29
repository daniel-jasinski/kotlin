// K2: initializer type mismatch: expected 'String', actual 'Int'.
suspend fun s(i: Int) = i
fun <A, B> t(f: suspend (A) -> B, a: A): B = TODO()
fun f() { val x: Int = t(::s, 1); val y: String = t(::s, 1) }
