// K2: return type mismatch: expected 'MutableList<Any?>', actual 'MutableList<CapturedType(*)>'.
fun f(l: List<List<*>>): Any = l.map { it.toMutableList() }
fun g(l: List<MutableList<*>>): MutableList<out Any?> = l.map { it }.first()
fun <T> id(f: () -> MutableList<T>): MutableList<T> = f()
fun h(l: MutableList<*>) = id { l }
fun k(l: MutableList<*>): MutableList<Any?> = id { l }
