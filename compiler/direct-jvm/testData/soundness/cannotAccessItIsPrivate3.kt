// K2: cannot access 'var v: Any?': it is private/*private to this*/ in 'L'.
class L<out T> { private var v: T? = null; fun h(o: L<Any>) { o.v = 1 } }
