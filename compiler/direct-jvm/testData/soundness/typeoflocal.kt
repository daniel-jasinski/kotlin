// K2: syntax error: Unexpected tokens (use ';' to separate expressions on the same line).
import kotlin.reflect.typeOf
fun f(): Any { fun <T> g() = typeOf<List<T>>(); return g<Int>() }
