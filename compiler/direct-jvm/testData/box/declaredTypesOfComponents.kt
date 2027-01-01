// WITH_STDLIB
// The type that a destructuring declaration gives an entry also decides what its component function returns.
class Values(val all: List<Any?>) {
    operator fun <T> component1(): T = all[0] as T
    inline operator fun <reified T> component2(): T = if (all[1] is T) all[1] as T else error("no ${T::class}")
    operator fun <T : Any> component3(): List<T> = listOf(all[2] as T)
}
fun use(f: (Values) -> String) = f(Values(listOf("O", 7, 'c')))

fun box(): String {
    val (a: String, b: Int, c: List<Char>) = Values(listOf("K", 8, 'x'))
    val (n: Any?) = Values(listOf(null))
    val s = use { (x: String, y: Number, z: List<Any>) -> x + y + z }
    var t = ""
    for ((x: CharSequence, _: Int) in listOf(Values(listOf("l", 1)))) t += x.length
    return if (b == 8 && c == listOf('x') && n == null && s == "O7[c]" && t == "1") s.take(1) + a else "$a$b$c$n$s$t"
}
