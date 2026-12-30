// K2: 'protected (in A)' type 'A.H.Companion' is accessed from 'internal' inline declaration.
fun g(): Any = 1
open class A {
protected class H { companion object { val x = 1 } }
internal inline fun u() { H }
}
