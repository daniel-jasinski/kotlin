// K2: cannot access 'class C : Any': it is private in 'S'.
open class S { private class C }
fun f() = object : S() { val c: C? = null }
