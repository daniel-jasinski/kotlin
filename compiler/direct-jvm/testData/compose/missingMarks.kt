// CASE: inner
// FILE: a.kt
class Outer { inner class Inner(val x: Int) }
// FILE: main.kt
class Uses(val x: Outer.Inner)
fun box(): String { return Uses(Outer().Inner(1)).x.x.toString() }
// CASE: protected
// FILE: a.kt
open class Outer { protected class Nested(val x: Int) }
// FILE: main.kt
class Uses : Outer() { private val x = Nested(1); fun get() = x.x }
fun box(): String { return Uses().get().toString() }
