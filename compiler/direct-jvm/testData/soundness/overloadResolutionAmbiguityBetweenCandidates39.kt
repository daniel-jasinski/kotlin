// K2: overload resolution ambiguity between candidates:
typealias M = ArrayList<String>
val f = ::M
val g: () -> M = ::M
fun h(l: List<M>) = l.map(M::size)
