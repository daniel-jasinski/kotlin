// FILE: shapes.kt
package shapes
interface Shape { fun name(): String }
interface Line { companion object { operator fun invoke(n: Int) = "companion $n" } }

// FILE: more.kt
package shapes.more
import shapes.Shape
import shapes.Line
private class Shape(val inner: Shape, val n: Int) : Shape { override fun name() = "$n of " + inner.name() }
private class Line(val n: Int) { override fun toString() = "class $n" }
fun twice(s: Shape): Shape = Shape(Shape(s, 1), 2)
fun line(): Any = Line(3)
fun reference(): (Shape, Int) -> Shape = ::Shape
fun result(): String { val s = object : Shape { override fun name() = "square" }; return twice(s).name() + " " + line() + " " + reference()(s, 4).name() }

fun box(): String = result().let { if (it == "2 of 1 of square companion 3 4 of square") "OK" else it }
