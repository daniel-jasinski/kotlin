// K2: the signature of 'val x: Int' contains 'protected (in Companion)' type 'U.Companion.H.Companion', but is accessed from 'internal' inline ...
fun g(): Any = 1
class U {
companion object {
protected class H { companion object { val x = 1 } }
}
internal inline fun u() { run { H.x } }
}
