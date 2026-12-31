package forms.ga14
open class G<T> { open inner class H(val x: T) }
fun g() = object : G<String>() { fun h(c: H) = c.x.length }
