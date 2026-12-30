// K2: callable reference to 'private-in-class' declaration 'H' inside 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private class H
inline fun u(b: () -> Unit) { object { fun q() { ::H } } }
}
