// K2: callable reference to 'private-in-class' declaration 'h' inside 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private fun h() = 1
inline fun u(b: () -> Unit) { object { fun q() { ::h } } }
}
