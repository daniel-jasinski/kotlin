package sample

fun area(shape: Shape): Int = when (shape) {
    is Shape.Circle -> 3 * shape.radius * shape.radius
    Shape.Point -> 0
}

fun main() {
    println(Greeting.to(Name("world")))
    println(times(3) { "$it!" })
    println(listOf(Shape.Circle(2), Shape.Point).sumOf(::area))
}
