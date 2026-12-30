// K2: the signature of 'companion val entries: EnumEntries<A.H>' contains 'internal & protected (in A)' type 'A.H', but is accessed from 'inter...
fun g(): Any = 1
internal class A {
protected enum class H { E }
inline fun u(b: () -> Unit) { object { fun q() { H.entries } } }
}
