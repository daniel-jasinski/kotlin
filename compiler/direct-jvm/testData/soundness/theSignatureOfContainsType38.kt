// K2: the signature of 'constructor(): A.H' contains 'private-in-class' type 'A.H', but is accessed from 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private class H
inline fun u(b: () -> Unit) { object { fun q() { H() } } }
}
