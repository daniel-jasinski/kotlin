// K2: 'internal & protected (in A)' type 'A.H?' is accessed from 'internal' inline declaration.
fun g(): Any = 1
internal class A {
protected class H
inline fun u() { run { val x: H? = null } }
}
