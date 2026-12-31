package forms.ge6
open class G<T> { inner class H(val x: T); fun q(): H = TODO() }
open class Y<T> : G<T?>()
class Z<A : Any> : Y<A>() { fun f(): H = q(); fun g(h: H): A? = h.x }
