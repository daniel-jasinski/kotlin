// K2: 'protected (in Companion)' type 'U.Companion.H?' is accessed from 'internal' inline declaration.
fun g(): Any = 1
class U {
companion object {
protected class H
}
internal inline fun u() { run { val x: H? = null } }
}
