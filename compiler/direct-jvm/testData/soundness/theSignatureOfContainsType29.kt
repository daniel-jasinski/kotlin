// K2: the signature of 'enum entry E: A.H' contains 'internal & protected (in A)' type 'A.H', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
internal class A {
protected enum class H { E }
inline fun u(b: () -> Unit) { object { fun q() { H.E } } }
}
