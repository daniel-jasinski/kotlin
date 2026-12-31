// K2: null cannot be a value of a non-null type 'String'.
fun interface CP<out T> { operator fun invoke(): T }
object BA { operator fun invoke(p: () -> String?) = 1; operator fun invoke(p: CP<String>) = 2 }
fun f() = BA { "" }
fun g() = BA { null }
