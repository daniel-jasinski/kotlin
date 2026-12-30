// K2: the signature of 'companion val entries: EnumEntries<U.Companion.H>' contains 'protected (in Companion)' type 'U.Companion.H', but is acc...
fun g(): Any = 1
class U {
companion object {
protected enum class H { E }
}
internal inline fun u() { run { H.entries } }
}
