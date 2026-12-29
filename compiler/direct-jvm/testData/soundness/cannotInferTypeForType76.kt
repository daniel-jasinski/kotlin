// K2: cannot infer type for type parameter 'K'. Specify it explicitly.
import java.util.*
fun <K> f(m: Map<out K, K>) {}
fun t() { f(HashMap()) }
