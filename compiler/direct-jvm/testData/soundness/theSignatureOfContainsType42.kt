// K2: the signature of 'val x: Int' contains 'private-in-class' type 'A.H', but is accessed from 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private object H { val x = 1 }
inline fun u(b: () -> Unit) { object { fun q() { H.x } } }
}
