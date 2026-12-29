// K2: property must be initialized or be abstract.
open class A { val x: Any?
 init { this as I; x = "" } }
interface I { val x: Any? }
