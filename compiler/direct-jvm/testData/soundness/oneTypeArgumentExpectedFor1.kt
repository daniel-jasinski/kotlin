// K2: one type argument expected for 'typealias M<K> = Map<K, Int>'.
typealias M<K> = Map<K, Int>
fun f(l: List<M<String>>) = l.map(M::size)
