package forms.gi10
import java.util.concurrent.*
fun f(m: ConcurrentHashMap<String, Int>) = m.putIfAbsent("", 1)
fun g(m: ConcurrentHashMap<String, Int>) = m.entries.first().value
fun h(m: ConcurrentHashMap<String, Int>) = m.map { it.value }
