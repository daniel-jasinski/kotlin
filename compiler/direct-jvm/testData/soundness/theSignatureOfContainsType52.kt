// K2: the signature of 'constructor(): U.Companion.H' contains 'protected (in Companion)' type 'U.Companion.H', but is accessed from 'internal'...
fun g(): Any = 1
class U {
companion object {
protected class H
}
internal inline fun u() { H() }
}
