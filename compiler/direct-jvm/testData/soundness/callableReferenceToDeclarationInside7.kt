// K2: callable reference to 'protected (in A)' declaration 'H' inside 'internal' inline declaration.
fun g(): Any = 1
class A {
protected class H
internal inline fun u() { run { ::H } }
}
