// K2: method 'contains' from ConcurrentHashMap might have unexpected semantics: it calls 'containsValue' instead of 'containsKey'. Use the expl...
import java.util.concurrent.*
operator fun ConcurrentHashMap<String, Int>.contains(x: String): Boolean = containsKey(x)
fun g(x: ConcurrentHashMap<String, Int>) = "" in x
