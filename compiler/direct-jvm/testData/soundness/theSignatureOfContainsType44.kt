// K2: the signature of 'enum entry E: A.H' contains 'private-in-class' type 'A.H', but is accessed from 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private enum class H { E }
inline fun u(b: () -> Unit) { object { fun q() { H.E } } }
}
