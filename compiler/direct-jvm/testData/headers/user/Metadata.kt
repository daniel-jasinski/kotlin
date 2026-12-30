package user

import library.*

suspend inline fun <T> attempt(body: () -> T): T = body()
suspend inline fun <reified T> reified(body: () -> T): T = body()
inline fun <T> plain(body: () -> T): T = body()
class Inlines<T> {
    suspend inline fun a(f: () -> T) = f()
    inline var v: Int
        get() = 1
        set(v) {}
}

class ByGeneric(val d: Generic) : Generic by d
class ByFunctions(val d: Functions) : Functions by d
interface Own<A, R> {
    fun go(a: A): R
    fun <T> one(f: () -> T): T
    fun <T, K : T> two(f: () -> T): T = f()
    var <T> List<T>.count: Int
    var q: Int
        get() = 1
        set(x) {}
}
class ByOwn(val s: Own<String, Int>) : Own<String, Int> by s

class Handlers(private val h: Handler, val k: (name: String) -> Unit, val l: List<(request: Int) -> Unit>)
fun handler(h: Handler, x: Handler?): Handler = h
val noHandler: Handler? = null
