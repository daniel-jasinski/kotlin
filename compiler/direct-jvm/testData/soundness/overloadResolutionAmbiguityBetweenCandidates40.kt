// K2: overload resolution ambiguity between candidates:
typealias M = MutableList<out CharSequence>
fun f(l: List<M>) = l.map(M::size)
val g = M::first
