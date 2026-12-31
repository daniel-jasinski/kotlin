package forms.ge10
open class G<T> { inner class H { inner class I(val x: T) } }
class Z : G<String>() { fun h(c: H.I) = c.x.length; fun j(c: H) = c.I("").x.length }
