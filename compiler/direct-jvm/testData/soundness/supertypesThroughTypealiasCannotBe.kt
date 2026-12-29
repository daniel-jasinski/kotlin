// K2: supertypes through typealias cannot be nullable.
interface I
typealias N = I?
class C : N
