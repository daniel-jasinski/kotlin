// K2: unresolved reference 'A' on receiver of type 'String'.
open class B { val Y = "x" }
class C : B() { enum class Y { A } ; fun t() = Y.A.name }
