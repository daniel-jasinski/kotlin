package forms.gh3
import java.util.concurrent.*
suspend fun f(m: ConcurrentHashMap<String, Int>, n: Int?) = m.getOrPut("") { n }
