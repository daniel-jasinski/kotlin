package forms.gb4
open class A<T> { inner class I { fun f() = (this@A as B).z() } }
class B<T> : A<T>() { fun z(): T = TODO() }
