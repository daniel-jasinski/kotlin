// K2: argument type mismatch: actual type is 'I', but 'S' was expected.
class O<T> { fun c(x: T) {}; fun p(): T = null!! }
fun <T> pcla(l: (O<T>) -> Unit): T = null!!
open class B
class S : B() { fun m() {} }
object I : B()
fun <D> D.fix() {}
fun t() = pcla { o -> o.c(S()); o.p().fix(); o.c(I) }
