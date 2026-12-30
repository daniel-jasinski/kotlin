// K2: callable reference to 'internal & protected (in A)' declaration 'H' inside 'internal' inline declaration.
fun g(): Any = 1
internal class A {
protected class H
inline fun u(b: () -> Unit) { object { fun q() { ::H } } }
}
