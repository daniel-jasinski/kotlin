// K2: 'private-in-class' type 'A.H?' is accessed from 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private class H
inline fun u(b: () -> Unit) { object { fun q() { val x: H? = null } } }
}
