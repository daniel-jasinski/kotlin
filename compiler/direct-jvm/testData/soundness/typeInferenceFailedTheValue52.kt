// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types, receiver type, or expected t...
import java.util.EnumMap
enum class E { A }
open class F<P>(val data: EnumMap<P, Any?>) where P : Enum<P>, P : () -> Unit
fun t(n: F<*>) { val m = n.data; m.get(E.A) }
