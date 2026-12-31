// K2: return type mismatch: expected 'Int', actual 'Int?'.
import java.util.concurrent.*
fun n(): Int? = 1
fun <T> p(m: ConcurrentHashMap<String, T>, b: () -> T): T = b()
fun f(m: ConcurrentHashMap<String, Int>) = p(m) { n() }
