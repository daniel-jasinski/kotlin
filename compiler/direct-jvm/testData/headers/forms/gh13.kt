package forms.gh13
import java.util.concurrent.*
class V { fun q() = 1 }
fun n(): V? = null
val c = ConcurrentHashMap<String, V>()
fun f() = m.getOrPut("") { n() }
val m = ConcurrentHashMap<String, V>()
fun g(x: String) = if (x == "") n() else try { m.getOrPut("") { n() } } catch (e: Exception) { null }
