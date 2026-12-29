// K2: explicit 'this' or 'super' call is required. There is no constructor in the superclass that can be called without arguments.
open class Super<T> { inner open class Inner }
class Sub : Super<Sub>() { inner class SI : Super<String>.Inner { constructor(); constructor(x: Int) : super() } }
