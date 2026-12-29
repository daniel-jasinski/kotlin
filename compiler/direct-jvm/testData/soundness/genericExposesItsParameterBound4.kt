// K2: 'public' generic exposes its 'private-in-file' parameter bound type 'C'.
private open class C
interface X { fun <T : C> f() }
