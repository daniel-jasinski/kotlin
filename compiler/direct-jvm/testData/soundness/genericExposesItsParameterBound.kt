// K2: 'public' generic exposes its 'private-in-file' parameter bound type 'C'.
private open class C
fun <T : C> f() {}
