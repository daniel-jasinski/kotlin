package forms.r17
typealias M = Map<String, Int>
fun f(l: List<M?>) = l.map(M?::orEmpty)
