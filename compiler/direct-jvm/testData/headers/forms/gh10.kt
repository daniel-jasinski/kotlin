package forms.gh10
import java.util.concurrent.*
fun f(m: ConcurrentHashMap<String, Int>) = m.getOrPut("") { null }
