// K2: 'protected (in A)' type 'A.H?' is accessed from 'internal' inline declaration.
fun g(): Any = 1
open class A {
protected class H
internal inline fun u() { val x: H? = null }
}
