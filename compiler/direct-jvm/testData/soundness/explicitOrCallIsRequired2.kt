// K2: explicit 'this' or 'super' call is required. There is no constructor in the superclass that can be called without arguments.
open class A(x: Int)
class B : A { constructor() }
