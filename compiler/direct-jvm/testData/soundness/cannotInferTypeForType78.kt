// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
import java.util.*
fun <T : Comparable<T>> mx(x: List<T>): T? = null
fun t() { mx(ArrayList()) }
