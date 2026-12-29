// WITH_STDLIB
class C<T> {
    val items: List<T>
        field = mutableListOf<T>()
    val text: Any
        field: String = "abc"
    val size get() = items.size

    fun add(t: T, other: C<String>) { items.add(t); other.items.add("s") }
    fun later(t: T) = { items.add(t) }
    fun length() = text.length

    class Nested { fun clear(c: C<Int>) = c.items.clear() }

    companion object {
        val number: Number
            field = 3
        fun more() = number + 1
    }
}

interface Named { val names: Collection<String> }
class Impl : Named {
    override val names: Collection<String>
        field = arrayListOf("x")
    fun first() = names[0]
}

val top: Collection<Int>
    field = arrayListOf(1)

fun box(): String {
    val c = C<Int>()
    val s = C<String>()
    c.add(1, s)
    check(c.later(2)())
    check(c.items == listOf(1, 2) && s.items == listOf("s") && c.size == 2 && c.length() == 3)
    C.Nested().clear(c)
    check(c.items.isEmpty() && C.number == 3 && C.more() == 4)
    check(Impl().first() == "x" && (Impl() as Named).names.size == 1)
    check(top[0] == 1)
    return "OK"
}
