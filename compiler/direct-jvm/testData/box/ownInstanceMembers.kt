// WITH_STDLIB
class Lazily<out T : Any>(private val make: () -> T) {
    private var value: T? = null
    fun get(): T { value?.let { return it }; return keep(make()) }
    private fun keep(x: T): T { value = x; return x }
    inner class View { fun clear() { value = null } }
    val view = object : () -> Boolean { override fun invoke() = value != null }
    fun later(): () -> Unit = { this.value = null; keep(get()) }
    fun reference() = ::value.get()
}

class Sink<in T> { private var last: T? = null; private fun last(): T? = last; fun put(x: T): Boolean { last = x; return last() == x } }

fun box(): String {
    var n = 0
    val l = Lazily { "v${++n}" }
    check(l.get() == "v1" && l.get() == "v1" && l.view())
    l.View().clear()
    check(!l.view() && l.reference() == null)
    l.later()()
    check(l.get() == "v2" && Sink<Any>().put("x"))
    return "OK"
}
