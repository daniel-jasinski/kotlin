package forms.gi1
import java.util.concurrent.*
fun <K, V> q(m: ConcurrentMap<K, V>): V = TODO()
fun f(m: ConcurrentHashMap<String, Int>) = q(m)
fun g(m: ConcurrentHashMap<String, Int>) = m.getOrPut("") { 1 }
fun h(m: ConcurrentMap<String, Int>) = q(m)
