// K2: the signature of 'val x: Int' contains 'internal & protected (in A)' type 'A.H', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
internal class A {
protected object H { val x = 1 }
inline fun u(b: () -> Unit) { object { fun q() { H.x } } }
}
