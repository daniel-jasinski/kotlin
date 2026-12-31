package forms.gi6
import java.util.concurrent.*
fun f(m: ConcurrentHashMap<String, Int>, c: ConcurrentMap<String, Int?>) { var x = m as ConcurrentMap<String, Int>; x = m; val y: ConcurrentMap<String, Int?> = m }
