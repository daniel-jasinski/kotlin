package forms.gf6
open class G<T> { inner class H(val x: T) }
class Z<A> : G<List<A>>() { val p: H = H(listOf()); val q = { h: H -> h.x[0] }; init { val z: H = p } }
