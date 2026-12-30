// K2: 'private-in-class' type 'A.H' is accessed from 'private-in-file' inline declaration.
fun g(): Any = 1
private class A {
private class H
internal inline fun u() { run { H() } }
}
