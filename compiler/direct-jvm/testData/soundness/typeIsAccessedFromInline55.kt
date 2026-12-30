// K2: 'protected (in Companion)' type 'U.Companion.H.Companion' is accessed from 'internal' inline declaration.
fun g(): Any = 1
class U {
companion object {
protected class H { companion object { val x = 1 } }
}
internal inline fun u() { run { H } }
}
