// K2: callable reference to 'protected (in Companion)' declaration 'H' inside 'internal' inline declaration.
fun g(): Any = 1
class U {
companion object {
protected class H
}
internal inline fun u() { run { ::H } }
}
