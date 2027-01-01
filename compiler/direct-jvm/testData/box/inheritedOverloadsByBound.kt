open class Checks {
    fun <T> that(t: T) = "any "
    fun <T : Comparable<T>> that(t: T) = "comparable "
    fun <T : CharSequence> that(t: T) = "text "
}

class Plain

class Test : Checks() {
    fun all() = that(Plain()) + that(1) + that(StringBuilder() as CharSequence)
}

interface Left { fun <T : Number> f(t: T): String = "number " }
interface Right { fun <T : CharSequence> f(t: T): String = "text " }
class Both : Left, Right

open class Base { open fun <T : Number> g(t: T): String = "base " }
class Derived : Base() {
    fun <T : CharSequence> g(t: T): String = "derived "
    override fun <N : Number> g(t: N): String = "overridden "
}

fun box(): String {
    val a = Test().all()
    val b = Both().f(1) + Both().f("")
    val c = Derived().g(1) + Derived().g("")
    return if (a == "any comparable text " && b == "number text " && c == "overridden derived ") "OK" else a + b + c
}
