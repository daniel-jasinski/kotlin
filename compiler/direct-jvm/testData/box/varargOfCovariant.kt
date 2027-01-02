fun interface Take<in T> { fun take(t: T) }
interface Stream<out T> { fun each(to: Take<T>) }
class Of<T>(val items: List<T>) : Stream<T> { override fun each(to: Take<T>) { for (i in items) to.take(i) } }
fun <T> merged(vararg s: Stream<T>): Stream<T> = object : Stream<T> { override fun each(to: Take<T>) { for (x in s) x.each(to) } }
private fun result(): String { var r = ""; val more = arrayOf(Of(listOf(7)), Of(listOf(8))); merged(Of(listOf(1, 2)), Of(listOf(3))).each { r += it + 1 }; merged(*more, Of(listOf(3))).each { r += it + 1 }; return r }

fun box(): String = result().let { if (it == "234894") "OK" else it }
