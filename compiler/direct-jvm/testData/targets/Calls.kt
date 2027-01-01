import library.direct
import library.plain
import library.twice

sealed interface Shape {
    object Point : Shape
}

// These stand beside inline functions, whose code the compiler must not copy here.
fun use() = plain() + twice(direct)
