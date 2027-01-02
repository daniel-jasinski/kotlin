class Box<T>(val v: T) { fun get(i: Int): T { log += "$i;"; return v } }
var log = ""
fun each(f: (Int) -> Unit) { f(1); f(2) }
fun <T> same(t: T): T { log += "same$t"; return t }
private fun result(): String {
    val m = mutableMapOf(1 to "a", 2 to "b", 3 to "c")
    m.keys.filter { it > 1 }.forEach(m::remove)
    each(Box("x")::get)
    each(Box(Unit)::get)
    each(Box<String?>(null)::get)
    return m.toString() + log
}

fun box(): String = result().let { if (it == "{1=a}1;2;1;2;1;2;") "OK" else it }
