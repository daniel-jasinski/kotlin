package forms.gh8
import java.util.concurrent.*
fun <T> n(x: T): T? = x
fun f(m: ConcurrentHashMap<String, Int>) = m.getOrPut("") { n(1) }
