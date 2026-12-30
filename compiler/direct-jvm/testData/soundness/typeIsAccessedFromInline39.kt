// K2: 'internal & protected (in A)' type 'A.H.Companion' is accessed from 'internal' inline declaration.
fun g(): Any = 1
internal class A {
protected class H { companion object { val x = 1 } }
inline fun u(b: () -> Unit) { object { fun q() { H } } }
}
