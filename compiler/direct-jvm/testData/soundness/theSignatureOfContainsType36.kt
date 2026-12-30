// K2: the signature of 'val x: Int' contains 'internal & protected (in A)' type 'A.H.Companion', but is accessed from 'internal' inline declara...
fun g(): Any = 1
internal class A {
protected class H { companion object { val x = 1 } }
inline fun u(b: () -> Unit) { object { fun q() { H.x } } }
}
