// WITH_STDLIB
import kotlin.reflect.typeOf

enum class E { A, B }

inline fun <reified T : Enum<T>> all() = enumValues<T>()
inline fun <reified T : Enum<T>> later(s: String): () -> T = { enumValueOf<T>(s) }
inline fun <reified T : Enum<T>> passed(s: String) = later<T>(s)
inline fun <reified T : Enum<T>> held(): Any = object { val x = enumValues<T>(); override fun toString() = x.joinToString() }
inline fun <reified T : Enum<T>> reference(): (String) -> T = ::enumValueOf
inline fun <reified T> name(): () -> String = { typeOf<T>().toString() }
inline fun <reified T> names() = name<List<T>>()() + name<T?>()()
inline fun <reified T> array(x: T): () -> Array<T> = { arrayOf(x) }
inline fun <reified T : Any> make(): T = T::class.java.getDeclaredConstructor().newInstance()
inline fun <reified T : Any> makeOrNull(b: Boolean): T? = if (b) make() else null
inline fun <reified T : Comparable<T>> sorted(l: List<T>) = l.sortedByDescending { it }.filterIsInstance<T>()

fun box(): String {
    if (all<E>().size != 2) return "values"
    if (later<E>("A")() != E.A || passed<E>("B")() != E.B) return "value of"
    if (held<E>().toString() != "A, B") return "object"
    if (reference<E>()("B") != E.B) return "reference"
    if (passed<Thread.State>("NEW")() != Thread.State.NEW) return "enum of Java"
    val n = names<String>()
    if (!n.startsWith("kotlin.collections.List<kotlin.String>") || !n.endsWith("kotlin.String?")) return "type: $n"
    if (array("")().javaClass != Array<String>::class.java) return "array"
    if (makeOrNull<StringBuilder>(true)?.length != 0 || makeOrNull<StringBuilder>(false) != null) return "expected type that can be null"
    if (sorted(listOf(1, 3, 2)) != listOf(3, 2, 1)) return "comparator"
    return "OK"
}
