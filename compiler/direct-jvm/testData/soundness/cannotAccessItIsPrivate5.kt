// K2: cannot access 'var v: T?': it is private/*private to this*/ in 'L'.
class L<out T> { private var v: T? = null; fun h() { this.v = null; this@L.v = null; with(this) { v } } }
