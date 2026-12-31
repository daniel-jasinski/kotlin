// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
typealias M = Map<String, Int>
fun Map<Int, Int>.w() = 1
fun f(l: List<M>) = l.map(M::w)
