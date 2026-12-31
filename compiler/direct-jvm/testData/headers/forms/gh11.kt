package forms.gh11
import java.util.concurrent.*
fun n(): Int? = 1
fun f(m: ConcurrentHashMap<String, Int>): Int? = m.getOrPut("") { n() }
