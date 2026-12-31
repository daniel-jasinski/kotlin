// K2: argument type mismatch: actual type is 'H.b', but 'T' was expected.
class T
val b = T()
fun take(x: T) {}
class H {
    object b
    fun m() { class b; take(b) }
}
fun box() = "OK"
