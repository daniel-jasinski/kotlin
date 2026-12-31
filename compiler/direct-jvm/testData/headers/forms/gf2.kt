package forms.gf2
open class G<T> { inner class H(val x: T) }
class Z<A> : G<List<A>>() { fun f() { fun h(c: H): A = c.x[0] } }
