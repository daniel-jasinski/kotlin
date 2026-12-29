// K2: one type argument expected. Use 'B<*>' if you do not intend to pass type arguments.
interface A<X, Y>; open class B<X> : A<List<X>, Int>
fun f(a: A<Set<String>, String>) = a is B
