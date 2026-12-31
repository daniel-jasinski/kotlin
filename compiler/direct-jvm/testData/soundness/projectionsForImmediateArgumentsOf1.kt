// K2: projections for immediate arguments of a supertype are prohibited.
open class G<T> { inner class H(val x: T) }
class Z : G<out String>() { fun f(h: H) = h.x }
