package forms.gh5
import java.util.concurrent.*
fun n(): Int? = 1
fun f(m: ConcurrentHashMap<String, Int>) = m.getOrPut("") { val z = n(); z }
