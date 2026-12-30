// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
var <T> MutableSet<T>.d: T? get() = null
    set(_) {}
fun <T> p(): T = TODO()
fun f() { var c: MutableSet<String>? = null
c = TODO()
c!!.d = p() }
