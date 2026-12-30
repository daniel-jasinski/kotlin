// K2: the signature of 'val x: Int' contains 'protected (in A)' type 'A.H', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
class A {
protected object H { val x = 1 }
internal inline fun u() { run { H.x } }
}
