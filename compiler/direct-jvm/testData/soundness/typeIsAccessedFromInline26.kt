// K2: 'protected (in A)' type 'A.H?' is accessed from 'internal' inline declaration.
fun g(): Any = 1
class A {
protected class H
internal inline fun u() { run { val x: H? = null } }
}
