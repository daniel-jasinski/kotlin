// K2: method 'contains' from ConcurrentHashMap might have unexpected semantics: it calls 'containsValue' instead of 'containsKey'. Use the expl...
import java.util.concurrent.*
class M : ConcurrentHashMap<String, Int>()
fun f(x: M) = "" in x
