// K2: 'public' generic exposes its 'private-in-file' parameter bound type 'C'.
private open class C
val <T : C> List<T>.f get() = 1
