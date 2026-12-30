// K2: the signature of 'val x: Int' contains 'protected (in A)' type 'A.H.Companion', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
class A {
protected class H { companion object { val x = 1 } }
internal inline fun u() { run { H.x } }
}
