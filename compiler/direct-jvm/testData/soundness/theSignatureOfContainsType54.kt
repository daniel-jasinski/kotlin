// K2: the signature of 'val x: Int' contains 'protected (in Companion)' type 'U.Companion.H', but is accessed from 'internal' inline declaration.
fun g(): Any = 1
class U {
companion object {
protected object H { val x = 1 }
}
internal inline fun u() { run { H.x } }
}
