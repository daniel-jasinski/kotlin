// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
typealias M = String?
fun f(l: List<M>) = l.map(M::length)
