package layers

sealed interface Shape { val name: String }
sealed class Solid(override val name: String) : Shape { abstract fun volume(): Int }
class Cube(val side: Int) : Solid("cube") { override fun volume() = side * side * side }
class Box(val a: Int, val b: Int, val c: Int) : Solid("box") { override fun volume() = a * b * c }
object Point : Shape { override val name get() = "point" }

open class Node<out T>(open val value: T) {
    open fun children(): List<Node<T>> = emptyList()
    fun size(): Int = 1 + children().sumOf { it.size() }
}

abstract class Visitor<R> {
    protected open val start: Int = 0
    abstract fun visit(shape: Shape): R
    open fun finish(result: R): R = result
}
