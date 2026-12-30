// K2: the signature of 'enum entry E: A.H' contains 'protected (in A)' type 'A.H', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
open class A {
protected enum class H { E }
}
class U : A() {
internal inline fun u() { H.E }
}
