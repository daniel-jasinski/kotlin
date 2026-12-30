// K2: the signature of 'enum entry E: U.Companion.H' contains 'protected (in Companion)' type 'U.Companion.H', but is accessed from 'internal' ...
fun g(): Any = 1
class U {
companion object {
protected enum class H { E }
}
internal inline fun u() { H.E }
}
