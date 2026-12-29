// K2: property must be initialized or be abstract.
open class A { val x: Any?
 init { this as B; x = "" } }
open class D { val x: Any? = 1 }
class B : D()
