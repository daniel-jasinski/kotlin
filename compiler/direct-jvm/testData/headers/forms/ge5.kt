package forms.ge5
open class G<T> { inner class H(val x: T) }
class Y<T> : G<T>()
class Z<A> : G<A>() { fun f(o: G<Int>) { val h: H = H(TODO()) ; val k: G<Int>.H = o.H(1) ; k.x + 1 } }
