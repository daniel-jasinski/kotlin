// K2: type arguments must be specified for outer class 'G'. Use the full class name to specify them.
open class G<T> { inner class H(val x: T) }
class Z<A> : G<List<A>>() { fun h(c: H): A = c.x[0]; inner class Q { fun h(c: H): A = c.x[0] } }
