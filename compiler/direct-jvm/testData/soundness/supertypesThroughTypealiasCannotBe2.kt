// K2: supertypes through typealias cannot be nullable.
open class I
typealias N = I?
class C : N()
val x = N()
