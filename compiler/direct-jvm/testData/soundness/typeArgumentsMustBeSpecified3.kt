// K2: type arguments must be specified for outer class 'G'. Use the full class name to specify them.
open class G<T> { inner class H(val x: T) }
class Z : G<String>() { companion object { fun h(c: H) = c.x } }
