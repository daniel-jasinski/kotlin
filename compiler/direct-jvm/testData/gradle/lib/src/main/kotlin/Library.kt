package sample

data class Name(val text: String)

sealed interface Shape {
    class Circle(val radius: Int) : Shape
    object Point : Shape
}

inline fun times(count: Int, action: (Int) -> String): String = buildString { for (i in 0 until count) append(action(i)) }

internal fun secret() = Greeting.to(Name("friend"))
