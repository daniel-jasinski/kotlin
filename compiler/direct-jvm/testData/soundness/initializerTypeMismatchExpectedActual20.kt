// K2: initializer type mismatch: expected 'MutableList<Number>', actual 'MutableList<CapturedType(out Number)>'.
fun <T> MutableList<T>.pop(): T = removeAt(0)
fun <T> MutableList<T>.swap(): MutableList<T> = this
fun f(l: MutableList<out Number>, m: MutableList<*>) { val n: Number = l.pop(); val o: Any? = m.pop(); val r: MutableList<out Number> = l.swap(); val q: MutableList<Number> = l.swap() }
