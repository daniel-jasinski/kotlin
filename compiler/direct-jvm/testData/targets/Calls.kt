import library.plain

sealed interface Shape {
    object Point : Shape
}

fun use() = plain()
