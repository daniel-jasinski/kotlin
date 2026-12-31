package forms.gh1
import java.util.concurrent.*
fun f(m: ConcurrentHashMap<String, Int>, n: Int?) = m.getOrPut("") { n }
