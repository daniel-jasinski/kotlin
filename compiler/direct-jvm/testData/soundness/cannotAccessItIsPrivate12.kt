// K2: cannot access 'typealias Q = String': it is private in 'A'.
open class A { private typealias Q = String }
class B : A() { val p: Q = "3" }
