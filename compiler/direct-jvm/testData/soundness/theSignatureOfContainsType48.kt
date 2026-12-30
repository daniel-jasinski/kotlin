// K2: the signature of 'companion val entries: EnumEntries<A.H>' contains 'private-in-class' type 'A.H', but is accessed from 'private-in-file'...
fun g(): Any = 1
private class A {
private enum class H { E }
inline fun u(b: () -> Unit) { object { fun q() { H.entries } } }
}
