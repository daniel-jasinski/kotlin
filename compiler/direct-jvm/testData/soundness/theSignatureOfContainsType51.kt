// K2: the signature of 'val x: Int' contains 'private-in-class' type 'A.H.Companion', but is accessed from 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private class H { companion object { val x = 1 } }
inline fun u(b: () -> Unit) { object { fun q() { H.x } } }
}
