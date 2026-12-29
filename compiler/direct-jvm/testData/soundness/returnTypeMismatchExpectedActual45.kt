// K2: return type mismatch: expected 'Unit', actual 'String'.
open class D { fun foo() = "OK" }
open class C : D() { fun bar(): Unit { return if (this is H) { super.foo() } else { "FAIL" } } }
class H : C()
