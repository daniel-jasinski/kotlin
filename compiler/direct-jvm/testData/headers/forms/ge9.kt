package forms.ge9
open class G<T> { inner class H(val x: T) }
fun g() = object : G<String>() { fun h(c: H) = c.x.length }
fun k() { class L : G<Int>() { fun h(c: H) = c.x + 1 } }
