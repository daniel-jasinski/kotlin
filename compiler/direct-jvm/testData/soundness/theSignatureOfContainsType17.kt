// K2: the signature of 'companion val entries: EnumEntries<A.H>' contains 'protected (in A)' type 'A.H', but is accessed from 'internal' inline...
fun g(): Any = 1
class A {
protected enum class H { E }
internal inline fun u() { run { H.entries } }
}
