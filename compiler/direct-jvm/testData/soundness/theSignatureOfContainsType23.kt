// K2: the signature of 'constructor(): A.H' contains 'internal & protected (in A)' type 'A.H', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
internal class A {
protected class H
inline fun u(b: () -> Unit) { object { fun q() { H() } } }
}
