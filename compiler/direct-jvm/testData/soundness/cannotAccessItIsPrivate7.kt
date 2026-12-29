// K2: cannot access 'val g: MutableList<Any?>?': it is private/*private to this*/ in 'L'.
class L<out T> { private val g: MutableList<T>? = null; fun h(o: L<Any?>) = o.g }
