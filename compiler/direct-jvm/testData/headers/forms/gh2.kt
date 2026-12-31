package forms.gh2
import java.util.concurrent.*
fun f(m: ConcurrentHashMap<String, Int>, n: Int?) = try { m.getOrPut("") { n } } catch (e: NullPointerException) { null }
