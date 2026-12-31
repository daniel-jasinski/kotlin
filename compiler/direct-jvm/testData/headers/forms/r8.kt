package forms.r8
typealias M = Map<String, *>
fun f(l: List<M>) = l.map(M::size)
fun M.q() = 1
fun g(l: List<M>) = l.map(M::q)
