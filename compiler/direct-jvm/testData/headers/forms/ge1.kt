package forms.ge1
open class G<T> { inner class H(val x: T); inner class K<S>(val x: T, val s: S) }
class Z : G<String>() { fun h(c: H) = c.x.length; fun k(c: K<Int>) = c.x.length + c.s; fun m() = H("").x.length }
